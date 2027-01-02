package com.homerun.domain.user.service;

import com.homerun.domain.user.dto.request.EmailVerificationConfirmRequest;
import com.homerun.domain.user.dto.request.EmailVerificationSendRequest;
import com.homerun.domain.user.dto.response.EmailVerificationConfirmResponse;
import com.homerun.domain.user.dto.response.EmailVerificationSendResponse;
import com.homerun.domain.user.entity.Provider;
import com.homerun.domain.user.entity.User;
import com.homerun.domain.user.entity.VerificationPurpose;
import com.homerun.domain.user.exception.AuthErrorCode;
import com.homerun.domain.user.repository.EmailVerificationRepository;
import com.homerun.domain.user.repository.UserRepository;
import com.homerun.global.exception.BusinessException;
import com.homerun.infra.mail.VerificationMailSender;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    // 번호를 계속 넣어 맞히는 공격을 막는다. 넘으면 번호를 다시 받아야 한다
    private static final int MAX_ATTEMPTS = 20;
    // 남의 메일함에 인증 메일을 계속 보내지 못하게 막는다
    private static final int MAX_SENDS = 20;

    private final SecureRandom secureRandom = new SecureRandom();
    private final UserRepository userRepository;
    private final EmailVerificationRepository verificationRepository;
    private final VerificationMailSender mailSender;

    public EmailVerificationSendResponse send(EmailVerificationSendRequest request) {
        VerificationPurpose purpose = request.purpose();
        String email = normalize(request.email());
        validateRecipient(purpose, email);

        if (verificationRepository.getSendCount(purpose, email) >= MAX_SENDS) {
            throw new BusinessException(AuthErrorCode.VERIFICATION_SEND_LIMIT_EXCEEDED,
                    Map.of("retryAfter", verificationRepository.getSendCountResetSeconds(purpose, email)));
        }
        if (!verificationRepository.startCooldown(purpose, email)) {
            throw new BusinessException(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON,
                    Map.of("retryAfter", verificationRepository.getCooldownSeconds(purpose, email)));
        }
        String code = "%06d".formatted(secureRandom.nextInt(1_000_000));
        try {
            mailSender.send(email, code, EmailVerificationRepository.CODE_VALIDITY.toMinutes());
        } catch (MailException e) {
            log.error("인증번호 메일 발송 실패", e);
            verificationRepository.cancelCooldown(purpose, email);
            throw new BusinessException(AuthErrorCode.MAIL_SEND_FAILED);
        }
        // 발송에 실패하면 이전 번호를 계속 쓸 수 있도록 성공한 뒤에 바꾼다
        verificationRepository.saveCode(purpose, email, code);
        verificationRepository.increaseSendCount(purpose, email);
        return new EmailVerificationSendResponse(
                EmailVerificationRepository.CODE_VALIDITY.toSeconds(),
                EmailVerificationRepository.RESEND_COOLDOWN.toSeconds());
    }

    public EmailVerificationConfirmResponse confirm(EmailVerificationConfirmRequest request) {
        VerificationPurpose purpose = request.purpose();
        String email = normalize(request.email());
        return switch (verificationRepository.consumeCode(purpose, email, request.code(), MAX_ATTEMPTS)) {
            case MATCHED -> {
                verificationRepository.resetSendCount(purpose, email);
                yield new EmailVerificationConfirmResponse(verificationRepository.createToken(purpose, email));
            }
            case MISMATCHED -> throw new BusinessException(AuthErrorCode.INVALID_VERIFICATION_CODE);
            case EXPIRED -> throw new BusinessException(AuthErrorCode.VERIFICATION_CODE_EXPIRED);
        };
    }

    private void validateRecipient(VerificationPurpose purpose, String email) {
        Optional<User> user = userRepository.findByEmail(email);
        if (purpose == VerificationPurpose.SIGNUP) {
            user.ifPresent(existing -> {
                throw new BusinessException(
                        AuthErrorCode.EMAIL_ALREADY_EXISTS, Map.of("provider", existing.getProvider()));
            });
            return;
        }
        // DB는 é와 e를 같은 글자로 본다. 비슷한 주소로 남의 계정을 인증하지 못하게 주소를 다시 비교한다
        user.filter(existing -> existing.getProvider() == Provider.EMAIL)
                .filter(existing -> existing.getEmail().equalsIgnoreCase(email))
                .orElseThrow(() -> new BusinessException(AuthErrorCode.USER_NOT_FOUND));
    }

    private String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
