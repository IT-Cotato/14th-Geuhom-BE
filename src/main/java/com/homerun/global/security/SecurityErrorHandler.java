package com.homerun.global.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homerun.global.exception.CommonErrorCode;
import com.homerun.global.exception.ErrorCode;
import com.homerun.global.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** 컨트롤러에 닿기 전에 막힌 요청도 공통 응답 형식으로 돌려준다. */
@Component
@RequiredArgsConstructor
public class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        ErrorCode errorCode = (ErrorCode) request.getAttribute(JwtAuthenticationFilter.ERROR_ATTRIBUTE);
        write(response, errorCode == null ? CommonErrorCode.UNAUTHORIZED : errorCode);
    }

    // 지금 쓰는 권한은 ONBOARDED 하나뿐이라 403은 항상 온보딩 미완료다
    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException e)
            throws IOException {
        write(response, CommonErrorCode.ONBOARDING_REQUIRED);
    }

    private void write(HttpServletResponse response, ErrorCode errorCode) throws IOException {
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.error(errorCode, null));
    }
}
