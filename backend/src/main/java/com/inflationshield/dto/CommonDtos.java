package com.inflationshield.dto;

import com.inflationshield.domain.Allocation;
import com.inflationshield.domain.AllocationSplit;

import java.math.BigDecimal;

public final class CommonDtos {

    private CommonDtos() {
    }

    public record AllocationDto(BigDecimal fdPercent, BigDecimal mfPercent, BigDecimal stockPercent) {
        public static AllocationDto of(Allocation a) {
            return a == null ? null : new AllocationDto(a.getFdPercent(), a.getMfPercent(), a.getStockPercent());
        }
    }

    public record SplitDto(BigDecimal fixedDeposit, BigDecimal mutualFund, BigDecimal stock, BigDecimal total) {
        public static SplitDto of(AllocationSplit s) {
            return new SplitDto(s.fixedDeposit(), s.mutualFund(), s.stock(), s.total());
        }
    }

    /** Expected yearly returns of a mix: nominal, after inflation, and whether it beats inflation. */
    public record ReturnsDto(BigDecimal nominalPercent, BigDecimal realPercent, boolean beatsInflation) {
    }
}
