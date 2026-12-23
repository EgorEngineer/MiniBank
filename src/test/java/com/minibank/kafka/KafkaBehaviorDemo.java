package com.minibank.kafka;

import com.minibank.config.KafkaProperties;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

public class KafkaBehaviorDemo {

    private static final Logger log = LoggerFactory.getLogger(KafkaBehaviorDemo.class);

    private static final String BOOTSTRAP = "localhost:9092";
    private static final String EVENTS_TOPIC = "transaction-events";
    private static final String DLQ_TOPIC = "transaction-events-dlq";

    public static void main(String[] args) throws Exception {
        String runName = args.length > 0 ? args[0] : "demo";
        recreateTopics();

        KafkaProperties properties = new KafkaProperties(
                BOOTSTRAP,
                EVENTS_TOPIC,
                DLQ_TOPIC,
                "transaction-notifications-" + runName,
                true);

        TransferEventConsumer consumer = new TransferEventConsumer(properties);
        TransferEventProducer producer = new TransferEventProducer(properties);
        consumer.start();
        Thread.sleep(1500);

        TransferEvent event = new TransferEvent(
                "evt-demo-1", 1L, 2L, new BigDecimal("250.00"), Instant.now().toString());

        log.info("DEMO STEP 1: sending the same event twice, eventId={}", event.eventId());
        producer.publish(event);
        producer.publish(event);
        Thread.sleep(2500);

        log.info("DEMO STEP 2: sending a corrupted message to {}", EVENTS_TOPIC);
        sendRaw("{broken-json");
        Thread.sleep(1500);
        log.info("Consumer running after corrupted message: {}", consumer.isRunning());

        log.info("DEMO STEP 3: sending a valid event after the corrupted message");
        TransferEvent nextEvent = new TransferEvent(
                "evt-demo-3", 2L, 3L, new BigDecimal("75.50"), Instant.now().toString());
        producer.publish(nextEvent);
        Thread.sleep(2500);

        log.info("DEMO STEP 4: reading {}", DLQ_TOPIC);
        List<String> dlqMessages = readDlq();
        log.info("DLQ message count: {}", dlqMessages.size());
        for (String message : dlqMessages) {
            log.info("DLQ message: {}", message);
        }

        log.info("DEMO RESULT: consumerRunning={}, dlqMessages={}", consumer.isRunning(), dlqMessages.size());

        consumer.stop();
        producer.close();
    }

    private static void recreateTopics() throws Exception {
        Properties adminConfig = new Properties();
        adminConfig.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP);
        try (Admin admin = Admin.create(adminConfig)) {
            try {
                admin.createTopics(List.of(
                        new NewTopic(EVENTS_TOPIC, 1, (short) 1),
                        new NewTopic(DLQ_TOPIC, 1, (short) 1))).all().get();
            } catch (Exception ignored) {
            }
            Thread.sleep(1000);
        }
    }

    private static void sendRaw(String payload) throws Exception {
        Properties config = new Properties();
        config.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP);
        config.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        config.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        try (KafkaProducer<String, String> rawProducer = new KafkaProducer<>(config)) {
            rawProducer.send(new ProducerRecord<>(EVENTS_TOPIC, "evt-broken", payload)).get();
        }
    }

    private static List<String> readDlq() {
        Properties config = new Properties();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, BOOTSTRAP);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "dlq-reader-" + System.nanoTime());
        config.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        config.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (KafkaConsumer<String, String> dlqConsumer = new KafkaConsumer<>(config)) {
            TopicPartition partition = new TopicPartition(DLQ_TOPIC, 0);
            dlqConsumer.assign(List.of(partition));
            dlqConsumer.seekToBeginning(List.of(partition));
            long deadline = System.currentTimeMillis() + 2000;
            List<String> messages = new ArrayList<>();
            while (System.currentTimeMillis() < deadline) {
                ConsumerRecords<String, String> records = dlqConsumer.poll(Duration.ofMillis(300));
                for (ConsumerRecord<String, String> record : records) {
                    messages.add(record.value());
                }
            }
            return messages;
        }
    }
}
