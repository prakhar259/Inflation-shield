package com.inflationshield.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * @param driftThreshold      percentage points of drift before a portfolio is flagged
 * @param smallPortfolioLimit below this value, new money goes to underweight assets instead of selling
 * @param minOrder            orders smaller than this are not created
 */
@ConfigurationProperties(prefix = "inflationshield.rebalance")
public record RebalanceProperties(BigDecimal driftThreshold, BigDecimal smallPortfolioLimit, BigDecimal minOrder) {

    public static RebalanceProperties defaults() {
        return new RebalanceProperties(new BigDecimal("5.00"), new BigDecimal("500000.00"), new BigDecimal("100.00"));
    }
}
