package com.homerun.global.exception;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TestController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    @DisplayName("BusinessException은 ErrorCode의 상태 코드와 data를 담아 응답한다")
    void businessException() throws Exception {
        mockMvc.perform(get("/business"))
                .andExpect(status().isForbidden())
                .andExpect(content().json("""
                        {"code": "FORBIDDEN", "message": "권한이 없습니다.", "data": {"recordId": 1}}
                        """));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"name\": \"\"}", "{잘못된 JSON"})
    @DisplayName("검증 실패와 읽을 수 없는 본문은 INVALID_INPUT으로 응답한다")
    void invalidInput(String body) throws Exception {
        mockMvc.perform(post("/valid").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }

    @Test
    @DisplayName("지원하지 않는 메서드는 405로 응답한다")
    void methodNotAllowed() throws Exception {
        mockMvc.perform(get("/valid"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }

    @Test
    @DisplayName("예상하지 못한 예외는 내부 메시지를 숨기고 500으로 응답한다")
    void unexpectedException() throws Exception {
        mockMvc.perform(get("/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_SERVER_ERROR"))
                .andExpect(jsonPath("$.message").value("서버 오류가 발생했습니다."));
    }

    @Test
    @DisplayName("Spring Security 예외는 500으로 바꾸지 않고 그대로 넘긴다")
    void securityException() {
        assertThatThrownBy(() -> mockMvc.perform(get("/denied")))
                .hasRootCauseInstanceOf(AccessDeniedException.class);
    }

    @RestController
    static class TestController {

        @GetMapping("/business")
        void business() {
            throw new BusinessException(CommonErrorCode.FORBIDDEN, Map.of("recordId", 1));
        }

        @PostMapping("/valid")
        void valid(@Valid @RequestBody TestRequest request) {
        }

        @GetMapping("/unexpected")
        void unexpected() {
            throw new IllegalStateException("내부 정보");
        }

        @GetMapping("/denied")
        void denied() {
            throw new AccessDeniedException("거부");
        }
    }

    record TestRequest(@NotBlank String name) {
    }
}
