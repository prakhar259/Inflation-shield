package com.inflationshield.service;

import com.inflationshield.domain.Money;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory price cache shared by the market data implementations, seeded with illustrative
 * demo prices. Stock prices are rounded to 2 places and NAVs to 4.
 */
@Component
public class PriceBook {

    private final Map<String, MarketDataService.Quote> stocks = new ConcurrentHashMap<>();
    private final Map<String, MarketDataService.Quote> funds = new ConcurrentHashMap<>();
    private final Clock clock;

    public PriceBook(Clock clock) {
        this.clock = clock;
        // Nasdaq-listed stocks and ETF. Prices are illustrative, not live quotes.
        seedStock("QQQ", "Invesco QQQ Trust (Nasdaq-100 ETF)", "520.00");
        seedStock("AAPL", "Apple Inc.", "230.00");
        seedStock("MSFT", "Microsoft Corporation", "445.00");
        seedStock("NVDA", "NVIDIA Corporation", "135.00");
        seedStock("GOOGL", "Alphabet Inc. Class A", "175.00");
        seedStock("AMZN", "Amazon.com, Inc.", "200.00");
        // Mutual funds by their Nasdaq fund tickers. NAVs are illustrative.
        seedFund("FNCMX", "Fidelity Nasdaq Composite Index Fund", "210.5000");
        seedFund("FCNTX", "Fidelity Contrafund", "20.4500");
        seedFund("VBIRX", "Vanguard Short-Term Bond Index Fund Admiral", "10.2000");
        seedFund("VIMAX", "Vanguard Mid-Cap Index Fund Admiral", "340.0000");
    }

    private void seedStock(String code, String name, String price) {
        stocks.put(code, new MarketDataService.Quote(code, name, Money.money(price), Instant.now(clock)));
    }

    private void seedFund(String code, String name, String nav) {
        funds.put(code, new MarketDataService.Quote(code, name, navScale(new BigDecimal(nav)), Instant.now(clock)));
    }

    public BigDecimal stockPrice(String symbol) {
        MarketDataService.Quote q = stocks.get(normalize(symbol));
        if (q == null) {
            throw new IllegalArgumentException("No price available for stock " + symbol);
        }
        return q.price();
    }

    public BigDecimal nav(String schemeCode) {
        MarketDataService.Quote q = funds.get(normalize(schemeCode));
        if (q == null) {
            throw new IllegalArgumentException("No NAV available for scheme " + schemeCode);
        }
        return q.price();
    }

    public String name(String code) {
        String key = normalize(code);
        MarketDataService.Quote q = stocks.containsKey(key) ? stocks.get(key) : funds.get(key);
        return q == null ? key : q.name();
    }

    public void putStockPrice(String symbol, BigDecimal price) {
        String key = normalize(symbol);
        String name = stocks.containsKey(key) ? stocks.get(key).name() : key;
        stocks.put(key, new MarketDataService.Quote(key, name, Money.money(Money.requirePositive(price, "Price")),
                Instant.now(clock)));
    }

    public void putNav(String schemeCode, BigDecimal nav) {
        String key = normalize(schemeCode);
        MarketDataService.Quote existing = funds.get(key);
        if (existing == null) {
            throw new IllegalArgumentException("Unknown scheme " + schemeCode);
        }
        funds.put(key, new MarketDataService.Quote(key, existing.name(),
                navScale(Money.requirePositive(nav, "NAV")), Instant.now(clock)));
    }

    public List<MarketDataService.Quote> stockQuotes() {
        return stocks.values().stream().sorted(Comparator.comparing(MarketDataService.Quote::code)).toList();
    }

    public List<MarketDataService.Quote> fundQuotes() {
        return funds.values().stream().sorted(Comparator.comparing(MarketDataService.Quote::code)).toList();
    }

    public List<String> stockSymbols() {
        return stockQuotes().stream().map(MarketDataService.Quote::code).toList();
    }

    private static String normalize(String code) {
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Instrument code is required");
        }
        return code.trim().toUpperCase();
    }

    private static BigDecimal navScale(BigDecimal nav) {
        return nav.setScale(Money.UNITS_SCALE, RoundingMode.HALF_UP);
    }
}
