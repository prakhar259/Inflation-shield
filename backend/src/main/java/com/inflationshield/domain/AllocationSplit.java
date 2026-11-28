package com.inflationshield.domain;

import java.math.BigDecimal;

/** An amount split into FD / MF / Stock parts. The parts always add up to {@link #total()}. */
public record AllocationSplit(BigDecimal fixedDeposit, BigDecimal mutualFund, BigDecimal stock) {

    public BigDecimal total() {
        return fixedDeposit.add(mutualFund).add(stock);
    }

    public BigDecimal amountFor(AssetType type) {
        return switch (type) {
            case FIXED_DEPOSIT -> fixedDeposit;
            case MUTUAL_FUND -> mutualFund;
            case STOCK -> stock;
        };
    }
}
