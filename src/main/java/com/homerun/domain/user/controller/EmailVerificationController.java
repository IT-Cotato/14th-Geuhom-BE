package com.homerun.domain.user.controller;

import com.homerun.domain.user.dto.request.EmailVerificationConfirmRequest;
import com.homerun.domain.user.dto.request.EmailVerificationSendRequest;
import com.homerun.domain.user.dto.response.EmailVerificationConfirmResponse;
import com.homerun.domain.user.dto.response.EmailVerificationSendResponse;
import com.homerun.domain.user.service.EmailVerificationService;
import com.homerun.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증")
@RestController
@RequestMapping("/api/v1/email-verifications")
@RequiredArgsConstructor
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    @Operation(summary = "이메일 인증번호 발송")
    @PostMapping
    public ApiResponse<EmailVerificationSendResponse> send(@Valid @RequestBody EmailVerificationSendRequest request) {
        return ApiResponse.success(emailVerificationService.send(request));
    }

    @Operation(summary = "인증번호 확인")
    @PostMapping("/confirm")
    public ApiResponse<EmailVerificationConfirmResponse> confirm(
            @Valid @RequestBody EmailVerificationConfirmRequest request) {
        return ApiResponse.success(emailVerificationService.confirm(request));
    }
}
