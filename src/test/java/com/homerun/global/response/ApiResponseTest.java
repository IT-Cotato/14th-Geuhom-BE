package com.homerun.global.response;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ApiResponseTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("성공 응답은 code, message, data 형식의 JSON이 된다")
    void successSerializesToCommonFormat() throws Exception {
        String json = objectMapper.writeValueAsString(ApiResponse.success(Map.of("teamId", 1)));

        assertThat(objectMapper.readTree(json)).isEqualTo(objectMapper.readTree("""
                {"code": "SUCCESS", "message": "요청에 성공했습니다.", "data": {"teamId": 1}}
                """));
    }
}
