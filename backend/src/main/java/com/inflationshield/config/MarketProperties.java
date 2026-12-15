package com.inflationshield.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param provider       "mock" (default) or "live"
 * @param defaultFund    scheme used for new MF money when the investor holds no fund
 * @param defaultStock   symbol used for new stock money when the investor holds no stock
 * @param finnhubApiKey  read from the FINNHUB_API_KEY environment variable
 */
@ConfigurationProperties(prefix = "inflationshield.market")
public record MarketProperties(String provider, long refreshMs, String defaultFund, String defaultStock,
                               String finnhubApiKey) {
}
