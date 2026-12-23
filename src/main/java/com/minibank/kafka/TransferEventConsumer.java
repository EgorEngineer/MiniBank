package com.minibank.kafka;

import com.minibank.config.KafkaProperties;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Component
@ConditionalOnProperty(prefix = "minibank.kafka", name = "consumer-enabled", havingValue = "true", matchIfMissing = true)
public class TransferEventConsumer implements SmartLifecycle {

  private static final Logger log = LoggerFactory.getLogger(TransferEventConsumer.class);

  private final KafkaProperties properties;
  private final ObjectMapper objectMapper;
  private final Set<String> processedEventIds = ConcurrentHashMap.newKeySet();
  private final KafkaProducer<String, String> dlqProducer;
  private KafkaConsumer<String, String> consumer;
  private Thread worker;
  private volatile boolean running;

  public TransferEventConsumer(KafkaProperties properties) {
    this.properties = properties;
    this.objectMapper = JsonMapper.builder().build();
    Properties producerConfig = new Properties();
    producerConfig.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.bootstrapServers());
    producerConfig.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
    producerConfig.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
    producerConfig.put(ProducerConfig.ACKS_CONFIG, "all");
    producerConfig.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

    this.dlqProducer = new KafkaProducer<>(producerConfig);
  }

  @Override
  public void start() {
    if (running) {
      return;
    }
    Properties config = new Properties();
    config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.bootstrapServers());
    config.put(ConsumerConfig.GROUP_ID_CONFIG, properties.consumerGroupId());
    config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
    config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");

    consumer = new KafkaConsumer<>(config);
    consumer.subscribe(List.of(properties.eventsTopic()));
    running = true;
    worker = new Thread(this::consumeLoop, "event-consumer");
    worker.setDaemon(true);
    worker.start();
  }

  private void consumeLoop() {
    try {
      while (running) {
        ConsumerRecords<String, String> records = consumer.poll(Duration.ofMillis(500));
        for (ConsumerRecord<String, String> record : records) {
          process(record);
        }
      }
    } finally {
      running = false;
    }
  }

  private void process(ConsumerRecord<String, String> record) {
    try {
      TransferEvent event = objectMapper.readValue(record.value(), TransferEvent.class);
      if (event == null || event.eventId() == null || event.eventId().isBlank()) {
        throw new IllegalArgumentException("Event id is missing");
      }
      if (!processedEventIds.add(event.eventId())) {
        log.info("Duplicate event skipped: eventId={}", event.eventId());
        return;
      }
      log.info("Notification delivered: eventId={}, fromAccountId={}, toAccountId={}, amount={}",
          event.eventId(), event.fromAccountId(), event.toAccountId(), event.amount()
      );
    } catch (Exception e) {
      log.error("Failed to process event from {}-{} at offset {}: {}",
          record.topic(), record.partition(), record.offset(), record.value(), e
      );
      sendToDlq(record, e);
    }
  }

  private void sendToDlq(ConsumerRecord<String, String> record, Exception cause) {
    String dlqTopic = properties.dlqTopic();
    try {
      ProducerRecord<String, String> dlqRecord = new ProducerRecord<>(dlqTopic, record.key(), record.value());
      dlqRecord.headers().add("original-topic", record.topic().getBytes(StandardCharsets.UTF_8));
      dlqRecord.headers().add("original-partition",
          Integer.toString(record.partition()).getBytes(StandardCharsets.UTF_8)
      );
      dlqRecord.headers().add("original-offset",
          Long.toString(record.offset()).getBytes(StandardCharsets.UTF_8)
      );
      dlqRecord.headers().add("error", String.valueOf(cause.getMessage()).getBytes(StandardCharsets.UTF_8));
      dlqProducer.send(
          dlqRecord, (metadata, exception) -> {
            if (exception != null) {
              log.error("Failed send message to DLQ topic {}", dlqTopic, exception);
            } else {
              log.info("Message sent to DLQ {}: partition={}, offset={}, payload={}",
                  metadata.topic(), metadata.partition(), metadata.offset(), record.value()
              );
            }
          }
      );
      dlqProducer.flush();
    } catch (Exception e) {
      log.error("Failed send message to DLQ topic {}", dlqTopic, e);
    }
  }

  @Override
  public void stop() {
    running = false;
    if (worker != null) {
      try {
        worker.join(5000);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
    }
    if (consumer != null) {
      consumer.close();
    }
    dlqProducer.close();
  }

  @Override
  public boolean isRunning() {
    return running;
  }

  @Override
  public boolean isAutoStartup() {
    return true;
  }

  @Override
  public int getPhase() {
    return 0;
  }
}
