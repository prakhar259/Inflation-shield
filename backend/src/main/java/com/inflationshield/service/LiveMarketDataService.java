package com.inflationshield.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.inflationshield.config.MarketProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Stock prices from Finnhub's quote endpoint, cached in the {@link PriceBook}. NAVs are not
 * available from Finnhub, so they stay as published by fund managers. The API key comes only from
 * the FINNHUB_API_KEY environment variable.
 */
@Service
@ConditionalOnProperty(name = "inflationshield.market.provider", havingValue = "live")
public class LiveMarketDataService implements MarketDataService {

    private static final Logger log = LoggerFactory.getLogger(LiveMarketDataService.class);

    private final PriceBook prices;
    private final Clock clock;
    private final RestClient client;
    private final String apiKey;
    private volatile Instant lastRefreshed;

    public LiveMarketDataService(PriceBook prices, Clock clock, MarketProperties properties) {
        if (properties.finnhubApiKey() == null || properties.finnhubApiKey().isBlank()) {
            throw new IllegalStateException(
                    "inflationshield.market.provider=live needs the FINNHUB_API_KEY environment variable");
        }
        this.prices = prices;
        this.clock = clock;
        this.apiKey = properties.finnhubApiKey();
        this.client = RestClient.builder().baseUrl("https://finnhub.io/api/v1").build();
        this.lastRefreshed = Instant.now(clock);
    }

    @Override
    public String providerName() {
        return "live";
    }

    @Override
    public BigDecimal stockPrice(String symbol) {
        return prices.stockPrice(symbol);
    }

    @Override
    public BigDecimal nav(String schemeCode) {
        return prices.nav(schemeCode);
    }

    @Override
    public String instrumentName(String code) {
        return prices.name(code);
    }

    @Override
    public List<Quote> stockQuotes() {
        return prices.stockQuotes();
    }

    @Override
    public List<Quote> fundQuotes() {
        return prices.fundQuotes();
    }

    @Override
    public void updateNav(String schemeCode, BigDecimal nav) {
        prices.putNav(schemeCode, nav);
    }

    /** Fetches a quote per known symbol. A failed symbol keeps its cached price and is logged. */
    @Override
    public void refresh() {
        for (String symbol : prices.stockSymbols()) {
            try {
                JsonNode quote = client.get()
                        .uri(b -> b.path("/quote").queryParam("symbol", symbol).queryParam("token", apiKey).build())
                        .retrieve()
                        .body(JsonNode.class);
                JsonNode current = quote == null ? null : quote.get("c");
                if (current != null && current.isNumber() && current.asText() != null) {
                    BigDecimal price = new BigDecimal(current.asText());
                    if (price.signum() > 0) {
                        prices.putStockPrice(symbol, price);
                    } else {
                        log.warn("Finnhub returned no price for {}; keeping cached price", symbol);
                    }
                }
            } catch (RestClientException | NumberFormatException e) {
                log.warn("Could not refresh {} from Finnhub: {}", symbol, e.getMessage());
            }
        }
        lastRefreshed = Instant.now(clock);
    }

    @Override
    public Instant lastRefreshed() {
        return lastRefreshed;
    }
}
