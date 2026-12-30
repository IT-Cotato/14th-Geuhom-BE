package com.homerun.domain.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AuthSignupRequest(
        @NotBlank String verificationToken,
        @NotNull String password,
        @NotNull Agreements agreements) {

    public record Agreements(boolean terms, boolean privacy) {
    }
}
