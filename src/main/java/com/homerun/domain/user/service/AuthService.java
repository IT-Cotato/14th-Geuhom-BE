package com.homerun.domain.user.service;

import com.homerun.domain.user.dto.request.AuthLoginRequest;
import com.homerun.domain.user.dto.response.AuthTokenResponse;
import com.homerun.domain.user.entity.Provider;
import com.homerun.domain.user.entity.User;
import com.homerun.domain.user.exception.AuthErrorCode;
import com.homerun.domain.user.repository.LoginFailRepository;
import com.homerun.domain.user.repository.RefreshTokenRepository;
import com.homerun.domain.user.repository.UserRepository;
import com.homerun.global.exception.BusinessException;
import com.homerun.global.security.JwtProvider;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginFailRepository loginFailRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;

    public AuthTokenResponse login(AuthLoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.USER_NOT_FOUND));
        if (user.getProvider() != Provider.EMAIL) {
            throw new BusinessException(AuthErrorCode.SOCIAL_ACCOUNT, Map.of("provider", user.getProvider()));
        }
        // 5회 이상 틀려도 로그인을 막지 않는다. 안내는 앱이 failCount를 보고 띄운다
        if (!passwordEncoder.matches(request.password(), user.getPassword())) {
            long failCount = loginFailRepository.increase(user.getId());
            throw new BusinessException(AuthErrorCode.INVALID_PASSWORD, Map.of("failCount", failCount));
        }
        loginFailRepository.reset(user.getId());
        return issueTokens(user);
    }

    public AuthTokenResponse reissue(String refreshToken) {
        User user = refreshTokenRepository.findUserId(refreshToken)
                .flatMap(userRepository::findById)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));
        AuthTokenResponse response = issueTokens(user);
        refreshTokenRepository.expireSoon(refreshToken);
        return response;
    }

    public void logout(Long userId, String refreshToken) {
        refreshTokenRepository.findUserId(refreshToken)
                .filter(userId::equals)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));
        refreshTokenRepository.delete(refreshToken);
    }

    private AuthTokenResponse issueTokens(User user) {
        return new AuthTokenResponse(
                jwtProvider.createAccessToken(user.getId()),
                refreshTokenRepository.create(user.getId()),
                user.getOnboardingStep());
    }
}
