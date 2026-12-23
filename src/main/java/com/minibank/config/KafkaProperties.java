package com.minibank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "minibank.kafka")
public record KafkaProperties(
        @DefaultValue("localhost:9092") String bootstrapServers,
        @DefaultValue("events") String eventsTopic,
        @DefaultValue("events-dlq") String dlqTopic,
        @DefaultValue("notifications") String consumerGroupId,
        @DefaultValue("true") boolean consumerEnabled) {
}
