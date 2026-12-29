package com.homerun.domain.user.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String email;

    private String password;

    // 지정하지 않으면 Hibernate가 MySQL ENUM 타입을 기대해 스키마 검증에 실패한다
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private Provider provider;

    private String providerId;

    private String nickname;

    private Long teamId;

    private LocalDateTime nicknameChangedAt;

    private LocalDateTime teamChangedAt;

    private LocalDateTime termsAgreedAt;

    private LocalDateTime privacyAgreedAt;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    public static User createEmailUser(String email, String encodedPassword, LocalDateTime agreedAt) {
        User user = new User();
        user.email = email;
        user.password = encodedPassword;
        user.provider = Provider.EMAIL;
        user.termsAgreedAt = agreedAt;
        user.privacyAgreedAt = agreedAt;
        return user;
    }

    public OnboardingStep getOnboardingStep() {
        if (nickname == null) {
            return OnboardingStep.NICKNAME;
        }
        return teamId == null ? OnboardingStep.TEAM : OnboardingStep.COMPLETED;
    }
}
