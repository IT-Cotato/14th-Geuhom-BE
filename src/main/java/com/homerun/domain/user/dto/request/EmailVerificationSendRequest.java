package com.homerun.domain.user.dto.request;

import com.homerun.domain.user.entity.VerificationPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EmailVerificationSendRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull VerificationPurpose purpose) {
}
