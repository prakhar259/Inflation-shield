package com.inflationshield.service;

import com.inflationshield.domain.MutualFund;
import com.inflationshield.domain.Stock;
import com.inflationshield.dto.MarketDtos.PricesResponse;
import com.inflationshield.dto.MarketDtos.QuoteDto;
import com.inflationshield.repository.AssetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/** Exposes prices, applies NAV updates, and keeps holdings in sync with the price cache. */
@Service
public class MarketService {

    private static final Logger log = LoggerFactory.getLogger(MarketService.class);

    private final MarketDataService marketData;
    private final AssetRepository assets;

    public MarketService(MarketDataService marketData, AssetRepository assets) {
        this.marketData = marketData;
        this.assets = assets;
    }

    /** Current cached prices and NAVs. */
    public PricesResponse prices() {
        return new PricesResponse(marketData.providerName(), marketData.lastRefreshed(),
                toDtos(marketData.stockQuotes()), toDtos(marketData.fundQuotes()));
    }

    /**
     * Publishes a new NAV and revalues every holding of that scheme.
     *
     * @throws IllegalArgumentException if the scheme is unknown or the NAV is not positive
     */
    @Transactional
    public QuoteDto updateNav(String schemeCode, BigDecimal nav) {
        marketData.updateNav(schemeCode, nav);
        BigDecimal published = marketData.nav(schemeCode);
        for (MutualFund fund : assets.findFundsByScheme(schemeCode)) {
            fund.updateNav(published);
        }
        return marketData.fundQuotes().stream()
                .filter(q -> q.code().equalsIgnoreCase(schemeCode))
                .findFirst()
                .map(q -> new QuoteDto(q.code(), q.name(), q.price(), q.updatedAt()))
                .orElseThrow();
    }

    /** Refreshes the cache and revalues all holdings. Runs on inflationshield.market.refresh-ms. */
    @Scheduled(fixedDelayString = "${inflationshield.market.refresh-ms:300000}", initialDelay = 60_000)
    @Transactional
    public void refreshAndSync() {
        marketData.refresh();
        syncHoldings();
    }

    /** Copies cached prices onto stored holdings so portfolio values match the market. */
    @Transactional
    public void syncHoldings() {
        int updated = 0;
        for (Stock stock : assets.findAllStocks()) {
            try {
                stock.updatePrice(marketData.stockPrice(stock.getSymbol()));
                updated++;
            } catch (IllegalArgumentException e) {
                log.debug("No market price for {}: {}", stock.getSymbol(), e.getMessage());
            }
        }
        for (MutualFund fund : assets.findAllFunds()) {
            try {
                fund.updateNav(marketData.nav(fund.getSchemeCode()));
                updated++;
            } catch (IllegalArgumentException e) {
                log.debug("No NAV for {}: {}", fund.getSchemeCode(), e.getMessage());
            }
        }
        log.debug("Synced prices for {} holdings", updated);
    }

    private static List<QuoteDto> toDtos(List<MarketDataService.Quote> quotes) {
        return quotes.stream().map(q -> new QuoteDto(q.code(), q.name(), q.price(), q.updatedAt())).toList();
    }
}
