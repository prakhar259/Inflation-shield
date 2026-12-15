package com.inflationshield.dto;

import com.inflationshield.account.Role;
import com.inflationshield.dto.CommonDtos.AllocationDto;
import com.inflationshield.dto.CommonDtos.SplitDto;
import com.inflationshield.workrequest.WorkRequestStatus;
import com.inflationshield.workrequest.WorkRequestType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class WorkRequestDtos {

    private WorkRequestDtos() {
    }

    public record WorkRequestDto(Long id, WorkRequestType type, WorkRequestStatus status, String summary,
                                 String senderName, Role senderRole, String receiver, String investorName,
                                 Long parentId, String message, String resolutionNote, String handledBy,
                                 LocalDateTime createdAt, LocalDateTime resolvedAt, Map<String, String> details,
                                 boolean canApprove, boolean canReject, boolean canComplete, boolean canCancel) {
    }

    public record CreateRebalanceRequest(
            @NotNull(message = "Investor is required") Long investorId,
            @DecimalMin(value = "0.00", message = "Contribution cannot be negative")
            @Digits(integer = 12, fraction = 2, message = "Contribution can have at most 2 decimal places")
            BigDecimal contribution,
            @Size(max = 1000, message = "Message is too long") String message) {
    }

    public record CreateAdvisoryRequest(
            @NotBlank(message = "Question is required") @Size(max = 1000, message = "Question is too long")
            String question) {
    }

    public record ActionRequest(@Size(max = 1000, message = "Note is too long") String note) {
    }

    public record RebalancePreview(Long investorId, String investorName, AllocationDto actual, AllocationDto target,
                                   SplitDto currentValues, SplitDto targetValues, SplitDto deltas,
                                   BigDecimal contribution, BigDecimal cashUsed, BigDecimal driftPercent,
                                   boolean needsRebalance, String mode, List<String> notes) {
    }

    public record ClientSummary(Long investorId, String name, int age, BigDecimal totalValue,
                                AllocationDto actual, AllocationDto target, BigDecimal driftPercent,
                                boolean needsRebalance, LocalDate lastRebalancedOn, boolean hasOpenRebalance) {
    }
}
