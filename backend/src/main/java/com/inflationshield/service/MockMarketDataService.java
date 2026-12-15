package com.inflationshield.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;

/** Default market data: the seeded demo prices, changed only by fund managers' NAV updates. */
@Service
@ConditionalOnProperty(name = "inflationshield.market.provider", havingValue = "mock", matchIfMissing = true)
public class MockMarketDataService implements MarketDataService {

    private final PriceBook prices;
    private final Clock clock;
    private volatile Instant lastRefreshed;

    public MockMarketDataService(PriceBook prices, Clock clock) {
        this.prices = prices;
        this.clock = clock;
        this.lastRefreshed = Instant.now(clock);
    }

    @Override
    public String providerName() {
        return "mock";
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

    /** Seeded prices do not move on their own; only the timestamp changes. */
    @Override
    public void refresh() {
        lastRefreshed = Instant.now(clock);
    }

    @Override
    public Instant lastRefreshed() {
        return lastRefreshed;
    }
}
