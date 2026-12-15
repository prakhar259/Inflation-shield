package com.inflationshield.dto;

import com.inflationshield.account.Role;
import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(@NotBlank(message = "Username is required") String username,
                               @NotBlank(message = "Password is required") String password) {
    }

    public record MeResponse(Long id, String username, String fullName, Role role, String organization,
                             String enterprise, String network, Long investorId) {
    }
}
