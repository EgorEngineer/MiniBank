package com.minibank.kafka;

import com.minibank.config.KafkaProperties;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Properties;

@Component
public class TransferEventProducer implements AutoCloseable {

  private static final Logger log = LoggerFactory.getLogger(TransferEventProducer.class);

  private final KafkaProducer<String, String> producer;
  private final ObjectMapper objectMapper;
  private final String topic;

  public TransferEventProducer(KafkaProperties properties) {
    this.topic = properties.eventsTopic();
    this.objectMapper = JsonMapper.builder().build();
    Properties config = new Properties();

    config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.bootstrapServers());
    config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
    config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
    config.put(ProducerConfig.ACKS_CONFIG, "all");
    config.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);

    this.producer = new KafkaProducer<>(config);
  }

  public void publish(TransferEvent event) {
    try {
      String payload = objectMapper.writeValueAsString(event);
      producer.send(
          new ProducerRecord<>(topic, event.eventId(), payload), (metadata, exception) -> {
            if (exception != null) {
              log.error("Failed deliver event {} to topic {}", event.eventId(), topic, exception);
            } else {
              log.info("Event {} delivered to {}-{} at offset {}",
                  event.eventId(), metadata.topic(), metadata.partition(), metadata.offset()
              );
            }
          }
      );
    } catch (Exception e) {
      log.error("Failed publish event {} to topic {}", event.eventId(), topic, e);
    }
  }

  @Override
  public void close() {
    producer.close();
  }
}
