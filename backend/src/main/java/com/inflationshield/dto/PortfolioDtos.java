package com.inflationshield.dto;

import com.inflationshield.domain.AssetType;
import com.inflationshield.domain.Transaction;
import com.inflationshield.dto.CommonDtos.AllocationDto;
import com.inflationshield.dto.CommonDtos.ReturnsDto;
import com.inflationshield.dto.CommonDtos.SplitDto;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class PortfolioDtos {

    private PortfolioDtos() {
    }

    public record HoldingDto(Long id, AssetType type, String name, String code, BigDecimal quantity,
                             BigDecimal price, BigDecimal principal, BigDecimal ratePercent,
                             LocalDate maturityDate, BigDecimal value) {
    }

    public record TransactionDto(Long id, Transaction.Type type, AssetType assetType, BigDecimal amount,
                                 String description, LocalDateTime occurredAt) {
    }

    public record PortfolioResponse(Long investorId, String investorName, int age, LocalDate asOf,
                                    BigDecimal totalValue, BigDecimal investedValue, BigDecimal cashBalance,
                                    BigDecimal freeCash, SplitDto values, AllocationDto actualAllocation,
                                    AllocationDto ageMix, AllocationDto goalMix, AllocationDto targetAllocation,
                                    String primaryGoal, ReturnsDto targetReturns, ReturnsDto actualReturns,
                                    BigDecimal inflationPercent, BigDecimal driftPercent, boolean needsRebalance,
                                    BigDecimal monthlyContribution, String advisorName,
                                    List<HoldingDto> holdings, List<TransactionDto> recentTransactions) {
    }

    public record AmountRequest(
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "1.00", message = "Amount must be at least 1.00")
            @DecimalMax(value = "100000000.00", message = "Amount is too large")
            @Digits(integer = 12, fraction = 2, message = "Amount can have at most 2 decimal places")
            BigDecimal amount) {
    }

    public record MonthlyContributionRequest(
            @NotNull(message = "Amount is required")
            @DecimalMin(value = "0.00", message = "Amount cannot be negative")
            @Digits(integer = 12, fraction = 2, message = "Amount can have at most 2 decimal places")
            BigDecimal amount) {
    }

    public record ContributionResponse(SplitDto split, AllocationDto mix, List<WorkRequestDtos.WorkRequestDto> requests,
                                       List<String> notes) {
    }

    public record InstallmentDto(Long id, LocalDate dueDate, SplitDto amounts, boolean executed) {
    }

    public record ProjectionPointDto(int year, BigDecimal contributed, BigDecimal nominalValue, BigDecimal realValue) {
    }

    public record ProjectionResponse(int years, BigDecimal initialAmount, BigDecimal monthlyContribution,
                                     AllocationDto mix, ReturnsDto expected, BigDecimal inflationPercent,
                                     List<ProjectionPointDto> points) {
    }
}
