package com.inflationshield.dto;

import com.inflationshield.dto.CommonDtos.AllocationDto;
import com.inflationshield.dto.CommonDtos.ReturnsDto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class GoalDtos {

    private GoalDtos() {
    }

    public record GoalRequest(
            @NotBlank(message = "Goal name is required") @Size(max = 80, message = "Name is too long") String name,
            @NotNull(message = "Target amount is required")
            @DecimalMin(value = "1000.00", message = "Target amount must be at least 1,000")
            @Digits(integer = 12, fraction = 2, message = "Amount can have at most 2 decimal places")
            BigDecimal targetAmount,
            @NotNull(message = "Target date is required") @Future(message = "Target date must be in the future")
            LocalDate targetDate) {
    }

    public record GoalResponse(Long id, String name, BigDecimal targetAmount, LocalDate targetDate,
                               BigDecimal yearsRemaining, boolean primary) {
    }

    /** Age mix, goal mix and the final (safer) mix for one goal. */
    public record GoalAllocationResponse(Long goalId, String goalName, int age, BigDecimal yearsRemaining,
                                         AllocationDto ageMix, AllocationDto goalMix, AllocationDto finalMix,
                                         String decidedBy, ReturnsDto finalReturns) {
    }
}
