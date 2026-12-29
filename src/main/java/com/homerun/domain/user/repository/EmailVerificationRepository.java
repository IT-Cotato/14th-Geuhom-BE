package com.homerun.domain.user.repository;

import com.homerun.domain.user.entity.VerificationPurpose;
import com.homerun.global.util.SecureTokens;
import java.time.Duration;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;

/** 인증번호, 재전송 대기, 인증 토큰을 Redis에 둔다. 용도가 다르면 서로 영향을 주지 않는다. */
@Repository
@RequiredArgsConstructor
public class EmailVerificationRepository {

    public static final Duration CODE_VALIDITY = Duration.ofMinutes(5);
    public static final Duration RESEND_COOLDOWN = Duration.ofMinutes(1);
    private static final Duration TOKEN_VALIDITY = Duration.ofMinutes(30);

    private final StringRedisTemplate redisTemplate;

    /** 대기 중이면 false */
    public boolean startCooldown(VerificationPurpose purpose, String email) {
        return Boolean.TRUE.equals(redisTemplate.opsForValue()
                .setIfAbsent(key("cooldown", purpose, email), "", RESEND_COOLDOWN));
    }

    public long getCooldownSeconds(VerificationPurpose purpose, String email) {
        return Math.max(1, redisTemplate.getExpire(key("cooldown", purpose, email)));
    }

    public void cancelCooldown(VerificationPurpose purpose, String email) {
        redisTemplate.delete(key("cooldown", purpose, email));
    }

    public void saveCode(VerificationPurpose purpose, String email, String code) {
        // 시도 횟수가 번호보다 먼저 사라지지 않게 조금 더 오래 둔다
        redisTemplate.opsForValue().set(key("attempts", purpose, email), "0", CODE_VALIDITY.plusMinutes(1));
        redisTemplate.opsForValue().set(key("code", purpose, email), code, CODE_VALIDITY);
    }

    public Optional<String> findCode(VerificationPurpose purpose, String email) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(key("code", purpose, email)));
    }

    public long increaseAttempts(VerificationPurpose purpose, String email) {
        return redisTemplate.opsForValue().increment(key("attempts", purpose, email));
    }

    /** 이미 지워졌으면 false */
    public boolean deleteCode(VerificationPurpose purpose, String email) {
        return Boolean.TRUE.equals(redisTemplate.delete(key("code", purpose, email)));
    }

    public String createToken(VerificationPurpose purpose, String email) {
        String token = SecureTokens.generate();
        redisTemplate.opsForValue().set(tokenKey(purpose, token), email, TOKEN_VALIDITY);
        return token;
    }

    public Optional<String> findEmailByToken(VerificationPurpose purpose, String token) {
        return Optional.ofNullable(redisTemplate.opsForValue().get(tokenKey(purpose, token)));
    }

    public void deleteToken(VerificationPurpose purpose, String token) {
        redisTemplate.delete(tokenKey(purpose, token));
    }

    private String tokenKey(VerificationPurpose purpose, String token) {
        return key("token", purpose, SecureTokens.hash(token));
    }

    private String key(String type, VerificationPurpose purpose, String value) {
        return "email-verification:" + type + ":" + purpose + ":" + value;
    }
}
