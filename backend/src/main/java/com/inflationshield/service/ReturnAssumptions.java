package com.inflationshield.service;

import com.inflationshield.domain.AssetType;
import com.inflationshield.domain.Money;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Illustrative yearly rates used for projections, as percents. Bound from
 * {@code inflationshield.returns.*} in application.yml.
 */
@ConfigurationProperties(prefix = "inflationshield.returns")
public record ReturnAssumptions(BigDecimal inflation, BigDecimal fixedDeposit,
                                BigDecimal mutualFund, BigDecimal stock) {

    /** Rates are normalized to 2 places (YAML reads 8.00 as the float 8.0). */
    public ReturnAssumptions {
        inflation = Money.percent(Money.requireNonNegative(inflation, "Inflation"));
        fixedDeposit = Money.percent(Money.requireNonNegative(fixedDeposit, "FD return"));
        mutualFund = Money.percent(Money.requireNonNegative(mutualFund, "MF return"));
        stock = Money.percent(Money.requireNonNegative(stock, "Stock return"));
    }

    /** The project defaults: inflation 8%, FD 7%, MF 10%, Stocks 13%. */
    public static ReturnAssumptions defaults() {
        return new ReturnAssumptions(new BigDecimal("8.00"), new BigDecimal("7.00"),
                new BigDecimal("10.00"), new BigDecimal("13.00"));
    }

    public BigDecimal rateFor(AssetType type) {
        return switch (type) {
            case FIXED_DEPOSIT -> fixedDeposit;
            case MUTUAL_FUND -> mutualFund;
            case STOCK -> stock;
        };
    }
}
