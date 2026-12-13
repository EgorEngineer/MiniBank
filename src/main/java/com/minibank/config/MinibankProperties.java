package com.minibank.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.math.BigDecimal;

@ConfigurationProperties(prefix = "minibank")
public record MinibankProperties(
        @DefaultValue("100000") BigDecimal largeTransferThreshold) {
}
