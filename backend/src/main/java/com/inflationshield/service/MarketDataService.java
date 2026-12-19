package com.inflationshield.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Source of stock prices and mutual fund NAVs. Implementations are picked by inflationshield.market.provider. */
public interface MarketDataService {

    record Quote(String code, String name, BigDecimal price, Instant updatedAt) {
    }

    /** "mock" or "live". */
    String providerName();

    /**
     * Latest cached price of a stock.
     *
     * @throws IllegalArgumentException if the symbol is unknown
     */
    BigDecimal stockPrice(String symbol);

    /**
     * Latest NAV of a mutual fund scheme.
     *
     * @throws IllegalArgumentException if the scheme is unknown
     */
    BigDecimal nav(String schemeCode);

    /** Display name of a stock or scheme, or the code itself if unknown. */
    String instrumentName(String code);

    List<Quote> stockQuotes();

    List<Quote> fundQuotes();

    /** Publishes a new NAV (fund manager action). */
    void updateNav(String schemeCode, BigDecimal nav);

    /** Pulls fresh prices from the source into the cache. Called on a schedule. */
    void refresh();

    Instant lastRefreshed();
}
