package com.homerun.domain.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.homerun.domain.user.entity.User;
import com.homerun.domain.user.entity.VerificationPurpose;
import com.homerun.domain.user.repository.EmailVerificationRepository;
import com.homerun.domain.user.repository.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

/** 동시 가입까지 확인하려고 롤백 대신 테스트마다 데이터를 지운다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EmailSignupTest {

    private static final String EMAIL = "signup@homerun.com";
    private static final String PASSWORD = "homerun2026";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private StringRedisTemplate redisTemplate;
    @Autowired private TransactionTemplate transactionTemplate;
    @MockitoBean private JavaMailSender mailSender;
    @MockitoSpyBean private EmailVerificationRepository verificationRepository;

    @BeforeEach
    @AfterEach
    void clean() {
        jdbcTemplate.update("DELETE FROM users WHERE email LIKE '%signup@homerun.com'");
        redisTemplate.delete(redisTemplate.keys("email-verification:*"));
    }

    @Test
    @DisplayName("인증번호 발송, 확인, 가입을 마치면 로그인할 수 있다")
    void signup() throws Exception {
        send(EMAIL, "SIGNUP")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresIn").value(300))
                .andExpect(jsonPath("$.data.resendAvailableIn").value(60));

        signup(verificationToken(EMAIL, mailedCode()), PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());

        User user = userRepository.findByEmail(EMAIL).orElseThrow();
        assertThat(user.getPassword()).startsWith("$2a$");
        assertThat(user.getTermsAgreedAt()).isNotNull();
        assertThat(user.getPrivacyAgreedAt()).isNotNull();
        call("/auth/login", Map.of("email", EMAIL, "password", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onboardingStep").value("NICKNAME"));
    }

    @Test
    @DisplayName("이미 가입된 이메일이면 가입 방식을 돌려주고 메일을 보내지 않는다")
    void sendToRegisteredEmail() throws Exception {
        saveUser(EMAIL);
        send(EMAIL.toUpperCase(), "SIGNUP")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.data.provider").value("EMAIL"));
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("비밀번호 재설정은 이메일로 가입한 계정에만 보낸다")
    void sendForPasswordReset() throws Exception {
        send(EMAIL, "PASSWORD_RESET").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        saveUser(EMAIL);
        send(EMAIL, "PASSWORD_RESET").andExpect(status().isOk());

        jdbcTemplate.update("UPDATE users SET provider = 'KAKAO' WHERE email = ?", EMAIL);
        send(EMAIL, "PASSWORD_RESET").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("글자 모양만 비슷한 이메일로는 남의 계정을 인증할 수 없다")
    void sendForPasswordResetWithSimilarEmail() throws Exception {
        saveUser(EMAIL);
        String similar = "sígnup@homerun.com";
        assertThat(userRepository.findByEmail(similar)).isPresent();

        send(similar, "PASSWORD_RESET").andExpect(status().isNotFound());
        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    @DisplayName("1분 안에 다시 요청하면 남은 시간을 돌려준다")
    void resendTooSoon() throws Exception {
        send(EMAIL, "SIGNUP");
        send(EMAIL, "SIGNUP")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("VERIFICATION_RESEND_TOO_SOON"))
                .andExpect(jsonPath("$.data.retryAfter").isNumber());
    }

    @Test
    @DisplayName("재전송하면 이전 번호는 쓸 수 없다")
    void resend() throws Exception {
        verificationRepository.saveCode(VerificationPurpose.SIGNUP, EMAIL, "old");
        send(EMAIL, "SIGNUP");

        confirm(EMAIL, "SIGNUP", "old").andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_CODE"));
        confirm(EMAIL, "SIGNUP", mailedCode()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("재전송에 실패하면 이전 번호와 남은 시간이 유지되고 바로 다시 요청할 수 있다")
    void resendFailure() throws Exception {
        verificationRepository.saveCode(VerificationPurpose.SIGNUP, EMAIL, "123456");
        String key = "email-verification:code:SIGNUP:" + EMAIL;
        redisTemplate.expire(key, Duration.ofSeconds(100));
        doThrow(new MailSendException("실패")).when(mailSender).send(any(SimpleMailMessage.class));

        send(EMAIL, "SIGNUP").andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("MAIL_SEND_FAILED"));

        assertThat(redisTemplate.getExpire(key)).isBetween(90L, 100L);
        confirm(EMAIL, "SIGNUP", "123456").andExpect(status().isOk());
        doNothing().when(mailSender).send(any(SimpleMailMessage.class));
        send(EMAIL, "SIGNUP").andExpect(status().isOk());
    }

    @Test
    @DisplayName("발송 이력이 없거나 이미 쓴 번호면 VERIFICATION_CODE_EXPIRED")
    void confirmExpiredCode() throws Exception {
        confirm(EMAIL, "SIGNUP", "123456").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VERIFICATION_CODE_EXPIRED"));

        verificationRepository.saveCode(VerificationPurpose.SIGNUP, EMAIL, "123456");
        confirm(EMAIL, "SIGNUP", "123456").andExpect(status().isOk());
        confirm(EMAIL, "SIGNUP", "123456")
                .andExpect(jsonPath("$.code").value("VERIFICATION_CODE_EXPIRED"));
    }

    @Test
    @DisplayName("20번 틀리면 맞는 번호도 쓸 수 없고, 새 번호를 받으면 다시 할 수 있다")
    void tooManyAttempts() throws Exception {
        verificationRepository.saveCode(VerificationPurpose.SIGNUP, EMAIL, "123456");
        for (int i = 0; i < 20; i++) {
            confirm(EMAIL, "SIGNUP", "000000")
                    .andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_CODE"));
        }
        confirm(EMAIL, "SIGNUP", "123456").andExpect(jsonPath("$.code").value("VERIFICATION_CODE_EXPIRED"));

        send(EMAIL, "SIGNUP");
        confirm(EMAIL, "SIGNUP", mailedCode()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("20번 보내면 마지막 발송 24시간 뒤까지 더 보낼 수 없고, 다른 용도에는 영향이 없다")
    void sendLimit() throws Exception {
        saveUser(EMAIL);
        for (int i = 0; i < 20; i++) {
            sendWithoutCooldown("PASSWORD_RESET").andExpect(status().isOk());
        }
        String key = "email-verification:sends:PASSWORD_RESET:" + EMAIL;
        redisTemplate.expire(key, Duration.ofSeconds(100));

        String body = sendWithoutCooldown("PASSWORD_RESET").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("VERIFICATION_SEND_LIMIT_EXCEEDED"))
                .andReturn().getResponse().getContentAsString();
        assertThat(JsonPath.<Integer>read(body, "$.data.retryAfter")).isBetween(90, 100);
        verify(mailSender, times(20)).send(any(SimpleMailMessage.class));

        userRepository.delete(userRepository.findByEmail(EMAIL).orElseThrow());
        send(EMAIL, "SIGNUP").andExpect(status().isOk());
        assertThat(redisTemplate.getExpire("email-verification:sends:SIGNUP:" + EMAIL)).isGreaterThan(86_000L);
    }

    @Test
    @DisplayName("발송에 실패하면 횟수에 넣지 않고, 인증에 성공하면 횟수가 0이 된다")
    void sendCount() throws Exception {
        sendWithoutCooldown("SIGNUP").andExpect(status().isOk());
        doThrow(new MailSendException("실패")).when(mailSender).send(any(SimpleMailMessage.class));
        sendWithoutCooldown("SIGNUP").andExpect(status().isServiceUnavailable());
        assertThat(verificationRepository.getSendCount(VerificationPurpose.SIGNUP, EMAIL)).isEqualTo(1);

        verificationRepository.saveCode(VerificationPurpose.SIGNUP, EMAIL, "123456");
        confirm(EMAIL, "SIGNUP", "123456").andExpect(status().isOk());
        assertThat(verificationRepository.getSendCount(VerificationPurpose.SIGNUP, EMAIL)).isZero();
    }

    @Test
    @DisplayName("가입용과 비밀번호 재설정용 인증은 서로 바꿔 쓸 수 없다")
    void purposeIsSeparated() throws Exception {
        verificationRepository.saveCode(VerificationPurpose.PASSWORD_RESET, EMAIL, "123456");
        confirm(EMAIL, "SIGNUP", "123456").andExpect(jsonPath("$.code").value("VERIFICATION_CODE_EXPIRED"));

        signup(verificationRepository.createToken(VerificationPurpose.PASSWORD_RESET, EMAIL), PASSWORD)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"short1", "onlyletters", "1234567890", "has space 1", "한글비밀번호abc1", "a12345678901234567890"})
    @DisplayName("형식에 맞지 않는 비밀번호는 거절하고, 인증 토큰은 다시 쓸 수 있다")
    void invalidPassword(String password) throws Exception {
        String token = signupToken();
        signup(token, password).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PASSWORD_FORMAT"));
        signup(token, "homerun2026!").andExpect(status().isCreated());
    }

    @Test
    @DisplayName("필수 약관에 하나라도 동의하지 않으면 가입할 수 없다")
    void termsNotAgreed() throws Exception {
        call("/auth/signup", Map.of("verificationToken", signupToken(), "password", PASSWORD,
                "agreements", Map.of("terms", true)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("REQUIRED_TERMS_NOT_AGREED"));
        assertThat(userRepository.findByEmail(EMAIL)).isEmpty();
    }

    @Test
    @DisplayName("같은 이메일로 동시에 가입하면 한 명만 가입된다")
    void concurrentSignup() throws Exception {
        List<String> tokens = List.of(signupToken(), signupToken());
        assertThat(runConcurrently(tokens.stream().<Callable<Integer>>map(token ->
                () -> signup(token, PASSWORD).andReturn().getResponse().getStatus()).toList()))
                .containsExactlyInAnyOrder(201, 409);
    }

    @Test
    @DisplayName("같은 번호로 동시에 확인하면 한 번만 성공한다")
    void concurrentConfirm() throws Exception {
        verificationRepository.saveCode(VerificationPurpose.SIGNUP, EMAIL, "123456");
        assertThat(runConcurrently(Collections.nCopies(8, () ->
                confirm(EMAIL, "SIGNUP", "123456").andReturn().getResponse().getStatus())))
                .containsExactlyInAnyOrder(200, 400, 400, 400, 400, 400, 400, 400);
    }

    @Test
    @DisplayName("Redis에 인증번호 원문을 저장하지 않는다")
    void codeIsNotStoredInPlaintext() {
        verificationRepository.saveCode(VerificationPurpose.SIGNUP, EMAIL, "123456");
        assertThat(redisTemplate.opsForHash().values("email-verification:code:SIGNUP:" + EMAIL))
                .hasSize(2).doesNotContain("123456");
    }

    @Test
    @DisplayName("가입이 저장되지 않으면 인증 토큰을 다시 쓸 수 있고, 저장되면 쓸 수 없다")
    void tokenSurvivesRollback() throws Exception {
        String token = signupToken();
        transactionTemplate.executeWithoutResult(transaction -> {
            assertThatCode(() -> signup(token, PASSWORD).andExpect(status().isCreated())).doesNotThrowAnyException();
            transaction.setRollbackOnly();
        });
        signup(token, PASSWORD).andExpect(status().isCreated());
        signup(token, PASSWORD).andExpect(jsonPath("$.code").value("INVALID_VERIFICATION_TOKEN"));
    }

    @Test
    @DisplayName("가입이 저장된 뒤 인증 토큰을 지우지 못해도 가입은 성공한다")
    void tokenDeleteFailure() throws Exception {
        doThrow(new RedisConnectionFailureException("실패")).when(verificationRepository).deleteToken(any(), any());
        signup(signupToken(), PASSWORD).andExpect(status().isCreated());
        assertThat(userRepository.findByEmail(EMAIL)).isPresent();
    }

    private List<Integer> runConcurrently(List<Callable<Integer>> tasks) throws Exception {
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            List<Integer> results = new ArrayList<>();
            for (Future<Integer> result : executor.invokeAll(tasks)) {
                results.add(result.get());
            }
            return results;
        }
    }

    private String signupToken() {
        return verificationRepository.createToken(VerificationPurpose.SIGNUP, EMAIL);
    }

    private String verificationToken(String email, String code) throws Exception {
        return JsonPath.read(confirm(email, "SIGNUP", code).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(), "$.data.verificationToken");
    }

    private String mailedCode() {
        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, atLeastOnce()).send(message.capture());
        assertThat(message.getValue().getTo()).containsExactly(EMAIL);
        return message.getValue().getText().replaceAll("(?s).*?(\\d{6}).*", "$1");
    }

    private void saveUser(String email) {
        userRepository.saveAndFlush(User.createEmailUser(email, "x", LocalDateTime.now()));
    }

    private ResultActions send(String email, String purpose) throws Exception {
        return call("/email-verifications", Map.of("email", email, "purpose", purpose));
    }

    private ResultActions sendWithoutCooldown(String purpose) throws Exception {
        verificationRepository.cancelCooldown(VerificationPurpose.valueOf(purpose), EMAIL);
        return send(EMAIL, purpose);
    }

    private ResultActions confirm(String email, String purpose, String code) throws Exception {
        return call("/email-verifications/confirm", Map.of("email", email, "purpose", purpose, "code", code));
    }

    private ResultActions signup(String token, String password) throws Exception {
        return call("/auth/signup", Map.of("verificationToken", token, "password", password,
                "agreements", Map.of("terms", true, "privacy", true)));
    }

    private ResultActions call(String path, Map<String, ?> body) throws Exception {
        return mockMvc.perform(post("/api/v1" + path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }
}
