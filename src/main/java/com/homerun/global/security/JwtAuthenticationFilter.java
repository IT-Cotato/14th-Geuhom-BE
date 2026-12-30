package com.homerun.global.security;

import com.homerun.domain.user.entity.OnboardingStep;
import com.homerun.domain.user.service.UserService;
import com.homerun.global.exception.CommonErrorCode;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** 토큰이 유효하면 회원 ID를 principal로 등록한다. 온보딩을 끝낸 회원만 ONBOARDED 권한을 받는다. */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    static final String ERROR_ATTRIBUTE = "authError";
    private static final String BEARER = "Bearer ";

    private final JwtProvider jwtProvider;
    private final UserService userService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER)) {
            authenticate(request, header.substring(BEARER.length()));
        }
        chain.doFilter(request, response);
    }

    // 실패해도 여기서 막지 않는다. 로그인처럼 공개된 API는 만료된 토큰이 붙어 와도 동작해야 한다
    private void authenticate(HttpServletRequest request, String token) {
        try {
            Long userId = jwtProvider.parseUserId(token);
            userService.findOnboardingStep(userId).ifPresent(step ->
                    SecurityContextHolder.getContext().setAuthentication(
                            new UsernamePasswordAuthenticationToken(userId, null, authorities(step))));
        } catch (ExpiredJwtException e) {
            request.setAttribute(ERROR_ATTRIBUTE, CommonErrorCode.EXPIRED_ACCESS_TOKEN);
        } catch (JwtException | IllegalArgumentException e) {
            request.setAttribute(ERROR_ATTRIBUTE, CommonErrorCode.UNAUTHORIZED);
        }
    }

    private List<GrantedAuthority> authorities(OnboardingStep step) {
        return step == OnboardingStep.COMPLETED
                ? AuthorityUtils.createAuthorityList(SecurityConfig.ONBOARDED)
                : AuthorityUtils.NO_AUTHORITIES;
    }
}
