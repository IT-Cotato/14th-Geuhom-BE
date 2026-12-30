package com.homerun.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homerun.domain.user.entity.User;
import com.homerun.domain.user.repository.LoginFailRepository;
import com.homerun.domain.user.repository.UserRepository;
import com.homerun.global.security.JwtProvider;
import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthControllerTest {

    private static final String EMAIL = "user@homerun.com";
    private static final String PASSWORD = "homerun2026";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private LoginFailRepository loginFailRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManager entityManager;
    @Autowired private StringRedisTemplate redisTemplate;
    @Value("${auth.jwt-secret}") private String secret;

    private Long userId;

    @BeforeEach
    void setUp() {
        redisTemplate.delete(redisTemplate.keys("refresh-token:*"));
        userId = userRepository.saveAndFlush(
                User.createEmailUser(EMAIL, passwordEncoder.encode(PASSWORD), LocalDateTime.now())).getId();
        loginFailRepository.reset(userId);
    }

    @Test
    @DisplayName("로그인하면 토큰과 온보딩 단계를 돌려준다")
    void login() throws Exception {
        login(EMAIL, PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUCCESS"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.onboardingStep").value("NICKNAME"));
    }

    @Test
    @DisplayName("온보딩 단계는 저장된 닉네임과 응원팀으로 정해진다")
    void onboardingStep() throws Exception {
        updateUser("nickname = '길동이'");
        login(EMAIL, PASSWORD).andExpect(jsonPath("$.data.onboardingStep").value("TEAM"));

        completeOnboarding();
        login(EMAIL, PASSWORD).andExpect(jsonPath("$.data.onboardingStep").value("COMPLETED"));
    }

    @Test
    @DisplayName("이메일 형식이 아니면 INVALID_INPUT")
    void loginWithInvalidEmail() throws Exception {
        login("not-email", PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("가입되지 않은 이메일이면 USER_NOT_FOUND")
    void loginWithUnknownEmail() throws Exception {
        login("unknown@homerun.com", PASSWORD)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    @DisplayName("소셜로 가입한 이메일이면 SOCIAL_ACCOUNT와 가입 방식을 돌려준다")
    void loginWithSocialAccount() throws Exception {
        updateUser("provider = 'KAKAO', password = NULL");
        login(EMAIL, PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SOCIAL_ACCOUNT"))
                .andExpect(jsonPath("$.data.provider").value("KAKAO"));
    }

    @Test
    @DisplayName("비밀번호를 5번 넘게 틀려도 로그인할 수 있고, 성공하면 실패 횟수가 초기화된다")
    void failCount() throws Exception {
        for (int i = 1; i <= 6; i++) {
            login(EMAIL, "wrong-password1")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_PASSWORD"))
                    .andExpect(jsonPath("$.data.failCount").value(i));
        }
        login(EMAIL, PASSWORD).andExpect(status().isOk());
        login(EMAIL, "wrong-password1").andExpect(jsonPath("$.data.failCount").value(1));
    }

    @Test
    @DisplayName("재발급하면 새 리프레시 토큰은 180일, 이전 토큰은 1분 뒤 만료된다")
    void reissue() throws Exception {
        String oldToken = refreshToken(login(EMAIL, PASSWORD));

        String newToken = refreshToken(reissue(oldToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.onboardingStep").value("NICKNAME")));

        assertThat(newToken).isNotEqualTo(oldToken);
        Set<String> keys = redisTemplate.keys("refresh-token:*");
        assertThat(keys).hasSize(2).noneMatch(key -> key.contains(oldToken) || key.contains(newToken));
        assertThat(keys.stream().map(redisTemplate::getExpire).sorted().toList())
                .satisfiesExactly(
                        old -> assertThat(old).isBetween(50L, 60L),
                        fresh -> assertThat(fresh).isGreaterThan(Duration.ofDays(179).toSeconds()));
    }

    @Test
    @DisplayName("응답을 못 받은 앱은 이전 토큰으로 다시 재발급할 수 있고, 유예 시간은 늘어나지 않는다")
    void reissueRetry() throws Exception {
        String token = refreshToken(login(EMAIL, PASSWORD));
        String key = redisTemplate.keys("refresh-token:*").iterator().next();
        reissue(token).andExpect(status().isOk());
        redisTemplate.expire(key, Duration.ofSeconds(20));

        reissue(token).andExpect(status().isOk());

        assertThat(redisTemplate.getExpire(key)).isLessThanOrEqualTo(20);
    }

    @Test
    @DisplayName("없는 토큰이나 없는 회원의 토큰으로는 재발급할 수 없다")
    void reissueWithInvalidToken() throws Exception {
        reissue("invalid").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        String token = refreshToken(login(EMAIL, PASSWORD));
        userRepository.deleteById(userId);
        userRepository.flush();
        reissue(token).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }

    @Test
    @DisplayName("로그아웃하면 그 기기의 토큰만 쓸 수 없다")
    void logout() throws Exception {
        String phone = refreshToken(login(EMAIL, PASSWORD));
        String tablet = refreshToken(login(EMAIL, PASSWORD));

        logout(jwtProvider.createAccessToken(userId), phone).andExpect(status().isNoContent());

        reissue(phone).andExpect(status().isUnauthorized());
        reissue(tablet).andExpect(status().isOk());
    }

    @Test
    @DisplayName("다른 회원의 리프레시 토큰으로는 로그아웃할 수 없다")
    void logoutWithOthersToken() throws Exception {
        String token = refreshToken(login(EMAIL, PASSWORD));
        Long otherId = userRepository.saveAndFlush(
                User.createEmailUser("other@homerun.com", "x", LocalDateTime.now())).getId();

        logout(jwtProvider.createAccessToken(otherId), token)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
        reissue(token).andExpect(status().isOk());
    }

    @Test
    @DisplayName("토큰이 없거나 잘못되면 UNAUTHORIZED, 만료되면 EXPIRED_ACCESS_TOKEN")
    void unauthorized() throws Exception {
        mockMvc.perform(get("/api/v1/records"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        getRecords("invalid").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        getRecords(expiredToken()).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("EXPIRED_ACCESS_TOKEN"));
        getRecords(jwtProvider.createAccessToken(Long.MAX_VALUE)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("만료된 액세스 토큰이 붙어 와도 재발급은 된다")
    void reissueWithExpiredAccessToken() throws Exception {
        String token = refreshToken(login(EMAIL, PASSWORD));
        mockMvc.perform(post("/api/v1/auth/reissue")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", token))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("온보딩을 끝내기 전에는 메인 기능이 ONBOARDING_REQUIRED로 막힌다")
    void onboardingRequired() throws Exception {
        String token = jwtProvider.createAccessToken(userId);
        getRecords(token).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ONBOARDING_REQUIRED"));

        // 기록 API가 아직 없어서 보안 검사를 통과하면 404다
        completeOnboarding();
        mockMvc.perform(get("/api/v1/not-exists").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    private ResultActions login(String email, String password) throws Exception {
        return postAuth("/login", Map.of("email", email, "password", password), null);
    }

    private ResultActions reissue(String refreshToken) throws Exception {
        return postAuth("/reissue", Map.of("refreshToken", refreshToken), null);
    }

    private ResultActions logout(String accessToken, String refreshToken) throws Exception {
        return postAuth("/logout", Map.of("refreshToken", refreshToken), accessToken);
    }

    private ResultActions postAuth(String path, Map<String, String> body, String accessToken) throws Exception {
        MockHttpServletRequestBuilder request = post("/api/v1/auth" + path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body));
        if (accessToken != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
        return mockMvc.perform(request);
    }

    private ResultActions getRecords(String accessToken) throws Exception {
        return mockMvc.perform(get("/api/v1/records").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private String refreshToken(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.data.refreshToken");
    }

    private String expiredToken() {
        return new JwtProvider(secret, Duration.ofSeconds(-1)).createAccessToken(userId);
    }

    private void completeOnboarding() {
        jdbcTemplate.update("INSERT INTO teams VALUES (9999, '테스트 구단', 'TEST', 'https://example.com/a.png')");
        updateUser("nickname = '길동이', team_id = 9999");
    }

    private void updateUser(String assignments) {
        jdbcTemplate.update("UPDATE users SET " + assignments + " WHERE id = ?", userId);
        entityManager.clear();
    }
}
