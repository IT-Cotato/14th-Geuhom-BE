package com.homerun.domain.user.dto.response;

/** 단위는 초 */
public record EmailVerificationSendResponse(long expiresIn, long resendAvailableIn) {
}
