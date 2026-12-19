package com.inflationshield.dto;

import com.inflationshield.account.Role;
import com.inflationshield.ecosystem.EnterpriseType;
import com.inflationshield.ecosystem.OrganizationType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class AdminDtos {

    private AdminDtos() {
    }

    public record NetworkDto(Long id, String name, int enterpriseCount) {
    }

    public record CreateNetworkRequest(@NotBlank(message = "Name is required") @Size(max = 60) String name) {
    }

    public record EnterpriseDto(Long id, String name, EnterpriseType type, Long networkId, String networkName,
                                int organizationCount) {
    }

    public record CreateEnterpriseRequest(@NotBlank(message = "Name is required") @Size(max = 80) String name,
                                          @NotNull(message = "Type is required") EnterpriseType type,
                                          @NotNull(message = "Network is required") Long networkId) {
    }

    public record OrganizationDto(Long id, String name, OrganizationType type, Role role, Long enterpriseId,
                                  String enterpriseName, long accountCount) {
    }

    public record CreateOrganizationRequest(@NotBlank(message = "Name is required") @Size(max = 80) String name,
                                            @NotNull(message = "Type is required") OrganizationType type,
                                            Long enterpriseId) {
    }

    public record AccountDto(Long id, String username, String fullName, Role role, Long organizationId,
                             String organizationName, Long enterpriseId, String enterpriseName, boolean enabled) {
    }

    public record CreateAccountRequest(
            @NotBlank(message = "Username is required")
            @Pattern(regexp = "^[a-zA-Z0-9._-]{3,40}$", message = "Username: 3-40 letters, digits, dot, dash or underscore")
            String username,
            @NotBlank(message = "Password is required") @Size(min = 8, max = 100, message = "Password must be 8-100 characters")
            String password,
            @NotBlank(message = "Full name is required") @Size(max = 80) String fullName,
            @NotNull(message = "Role is required") Role role,
            Long organizationId,
            Long enterpriseId,
            @Past(message = "Date of birth must be in the past") LocalDate dateOfBirth,
            @DecimalMin(value = "0.00", message = "Monthly contribution cannot be negative")
            @Digits(integer = 12, fraction = 2) BigDecimal monthlyContribution,
            Long advisorId) {
    }

    public record EnabledRequest(@NotNull Boolean enabled) {
    }
}
