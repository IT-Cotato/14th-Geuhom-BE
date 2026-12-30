package com.homerun.domain.user.controller;

import com.homerun.domain.user.dto.request.AuthLoginRequest;
import com.homerun.domain.user.dto.request.AuthLogoutRequest;
import com.homerun.domain.user.dto.request.AuthReissueRequest;
import com.homerun.domain.user.dto.request.AuthSignupRequest;
import com.homerun.domain.user.dto.response.AuthSignupResponse;
import com.homerun.domain.user.dto.response.AuthTokenResponse;
import com.homerun.domain.user.service.AuthService;
import com.homerun.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증")
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "이메일 회원가입")
    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<AuthSignupResponse> signup(@Valid @RequestBody AuthSignupRequest request) {
        return ApiResponse.success(authService.signup(request));
    }

    @Operation(summary = "이메일 로그인")
    @PostMapping("/login")
    public ApiResponse<AuthTokenResponse> login(@Valid @RequestBody AuthLoginRequest request) {
        return ApiResponse.success(authService.login(request));
    }

    @Operation(summary = "토큰 재발급")
    @PostMapping("/reissue")
    public ApiResponse<AuthTokenResponse> reissue(@Valid @RequestBody AuthReissueRequest request) {
        return ApiResponse.success(authService.reissue(request.refreshToken()));
    }

    @Operation(summary = "로그아웃")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal Long userId, @Valid @RequestBody AuthLogoutRequest request) {
        authService.logout(userId, request.refreshToken());
    }
}
