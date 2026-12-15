package com.inflationshield.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class MarketDtos {

    private MarketDtos() {
    }

    public record QuoteDto(String code, String name, BigDecimal price, Instant updatedAt) {
    }

    public record PricesResponse(String provider, Instant lastRefreshed, List<QuoteDto> stocks, List<QuoteDto> funds) {
    }

    public record NavUpdateRequest(
            @NotNull(message = "NAV is required")
            @DecimalMin(value = "0.0001", message = "NAV must be positive")
            @Digits(integer = 10, fraction = 4, message = "NAV can have at most 4 decimal places")
            BigDecimal nav) {
    }
}
