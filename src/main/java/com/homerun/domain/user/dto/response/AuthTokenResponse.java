package com.homerun.domain.user.dto.response;

import com.homerun.domain.user.entity.OnboardingStep;

public record AuthTokenResponse(String accessToken, String refreshToken, OnboardingStep onboardingStep) {
}
