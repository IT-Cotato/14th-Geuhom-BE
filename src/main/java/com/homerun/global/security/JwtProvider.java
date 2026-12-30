package com.homerun.global.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtProvider {

    private final SecretKey key;
    private final Duration validity;

    public JwtProvider(
            @Value("${auth.jwt-secret}") String secret,
            @Value("${auth.access-token-validity}") Duration validity) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.validity = validity;
    }

    public String createAccessToken(Long userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(validity)))
                .signWith(key)
                .compact();
    }

    /** 만료되면 ExpiredJwtException, 잘못된 토큰이면 JwtException이나 IllegalArgumentException을 던진다. */
    public Long parseUserId(String accessToken) {
        return Long.valueOf(Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(accessToken).getPayload().getSubject());
    }
}
