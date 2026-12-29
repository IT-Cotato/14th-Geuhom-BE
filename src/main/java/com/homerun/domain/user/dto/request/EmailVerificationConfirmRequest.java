package com.homerun.domain.user.dto.request;

import com.homerun.domain.user.entity.VerificationPurpose;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record EmailVerificationConfirmRequest(
        @NotBlank String email,
        @NotNull VerificationPurpose purpose,
        @NotBlank String code) {
}
