package com.homerun.domain.user.service;

import com.homerun.domain.user.dto.request.AuthLoginRequest;
import com.homerun.domain.user.dto.request.AuthSignupRequest;
import com.homerun.domain.user.dto.response.AuthSignupResponse;
import com.homerun.domain.user.dto.response.AuthTokenResponse;
import com.homerun.domain.user.entity.Provider;
import com.homerun.domain.user.entity.User;
import com.homerun.domain.user.entity.VerificationPurpose;
import com.homerun.domain.user.exception.AuthErrorCode;
import com.homerun.domain.user.repository.EmailVerificationRepository;
import com.homerun.domain.user.repository.LoginFailRepository;
import com.homerun.domain.user.repository.RefreshTokenRepository;
import com.homerun.domain.user.repository.UserRepository;
import com.homerun.global.exception.BusinessException;
import com.homerun.global.security.JwtProvider;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class AuthService {

    // 영문과 숫자를 하나 이상 포함한 8~20자. 공백과 한글은 쓸 수 없다
    private static final Pattern PASSWORD_FORMAT =
            Pattern.compile("(?=.*[A-Za-z])(?=.*[0-9])[\\x21-\\x7E]{8,20}");

    private final UserRepository userRepository;
    private final EmailVerificationRepository verificationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final LoginFailRepository loginFailRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;

    /** 토큰 발급까지 실패 없이 끝나야 회원이 저장된다. 실패하면 인증 토큰이 남아 다시 시도할 수 있다. */
    @Transactional
    public AuthSignupResponse signup(AuthSignupRequest request) {
        if (!request.agreements().terms() || !request.agreements().privacy()) {
            throw new BusinessException(AuthErrorCode.REQUIRED_TERMS_NOT_AGREED);
        }
        if (!PASSWORD_FORMAT.matcher(request.password()).matches()) {
            throw new BusinessException(AuthErrorCode.INVALID_PASSWORD_FORMAT);
        }
        String email = verificationRepository.findEmailByToken(VerificationPurpose.SIGNUP, request.verificationToken())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_VERIFICATION_TOKEN));

        AuthTokenResponse tokens = issueTokens(saveEmailUser(email, request.password()));
        deleteTokenAfterCommit(request.verificationToken());
        return new AuthSignupResponse(tokens.accessToken(), tokens.refreshToken());
    }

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

    /** afterCompletion에서 난 예외는 Spring이 로그만 남기므로, 삭제에 실패해도 가입은 성공으로 응답한다. */
    private void deleteTokenAfterCommit(String verificationToken) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_COMMITTED) {
                    verificationRepository.deleteToken(VerificationPurpose.SIGNUP, verificationToken);
                }
            }
        });
    }

    private User saveEmailUser(String email, String password) {
        if (userRepository.findByEmail(email).isPresent()) {
            throw new BusinessException(AuthErrorCode.EMAIL_ALREADY_EXISTS);
        }
        try {
            return userRepository.saveAndFlush(
                    User.createEmailUser(email, passwordEncoder.encode(password), LocalDateTime.now()));
        } catch (DataIntegrityViolationException e) {
            // 확인과 저장 사이에 같은 이메일이 먼저 가입된 경우
            throw new BusinessException(AuthErrorCode.EMAIL_ALREADY_EXISTS);
        }
    }

    private AuthTokenResponse issueTokens(User user) {
        return new AuthTokenResponse(
                jwtProvider.createAccessToken(user.getId()),
                refreshTokenRepository.create(user.getId()),
                user.getOnboardingStep());
    }
}
