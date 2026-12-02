package com.baljaguk.ybsy.global.security.jwt;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.global.security.CurrentUserId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 필터가 실제 요청에서 동작하는지 확인한다.
 * 아직 /me 컨트롤러가 없어서, 이 테스트에서만 쓰는 컨트롤러(ProbeController)를 띄워 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(JwtAuthenticationFilterTest.ProbeController.class)
class JwtAuthenticationFilterTest {

    private static final String PROBE = "/test/whoami";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private JwtProperties jwtProperties;

    @Test
    @DisplayName("맞는 Bearer 토큰을 보내면 컨트롤러가 그 사용자 id 를 받는다")
    void validToken() throws Exception {
        // given
        String token = jwtTokenProvider.issue(42L).value();

        // when & then
        mockMvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string("42"));
    }

    @Test
    @DisplayName("토큰 없이 보호된 경로를 부르면 401 이다")
    void noToken() throws Exception {
        mockMvc.perform(get(PROBE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("형식이 깨진 토큰은 401 이다")
    void malformedToken() throws Exception {
        mockMvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("만료된 토큰은 401 이다")
    void expiredToken() throws Exception {
        // given: 1시간 전에 발급된 30분짜리 토큰
        Instant anHourAgo = Instant.now().minus(Duration.ofHours(1));
        JwtTokenProvider pastProvider = new JwtTokenProvider(jwtProperties, Clock.fixed(anHourAgo, ZoneOffset.UTC));
        String expired = pastProvider.issue(42L).value();

        // when & then
        mockMvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Bearer 가 아닌 방식(Basic)은 토큰으로 보지 않아 401 이다")
    void notBearer() throws Exception {
        mockMvc.perform(get(PROBE).header(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("공개 경로는 틀린 토큰을 보내도 열린다")
    void publicPathIgnoresBadToken() throws Exception {
        mockMvc.perform(get("/actuator/health").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isOk());
    }

    @RestController
    static class ProbeController {

        @GetMapping(PROBE)
        Long whoami(@CurrentUserId Long userId) {
            return userId;
        }
    }
}
