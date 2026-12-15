package com.inflationshield.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/** Terms used when a work request opens a new fixed deposit. */
@ConfigurationProperties(prefix = "inflationshield.fd")
public record FdProperties(BigDecimal defaultRate, int defaultTenureMonths, int compoundingPerYear) {
}
