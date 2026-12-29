package com.homerun.domain.user.dto.request;

import jakarta.validation.constraints.NotBlank;

public record AuthReissueRequest(@NotBlank String refreshToken) {
}
