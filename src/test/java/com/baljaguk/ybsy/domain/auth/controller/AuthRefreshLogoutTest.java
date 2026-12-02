package com.baljaguk.ybsy.domain.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.baljaguk.ybsy.domain.auth.entity.RefreshToken;
import com.baljaguk.ybsy.domain.auth.repository.RefreshTokenRepository;
import com.baljaguk.ybsy.domain.auth.service.RefreshTokenService;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * POST /auth/refresh · /auth/logout. Google 로그인 없이, 테스트에서 사용자와 Refresh 토큰을 직접 만들어 시작한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthRefreshLogoutTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private RefreshTokenService refreshTokenService;
    @Autowired private JwtTokenProvider jwtTokenProvider;

    @Test
    @DisplayName("Refresh 쿠키로 재발급하면 새 Access 토큰과 새 Refresh 쿠키를 받고, 쓴 토큰은 폐기된다")
    void refreshRotates() throws Exception {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        String oldToken = refreshTokenService.issue(user).value();

        // when
        MvcResult result = refresh(oldToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();

        // then: Access 토큰은 이 사용자 것
        String accessToken = JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
        assertThat(jwtTokenProvider.parseUserId(accessToken)).isEqualTo(user.getId());

        // then: 새 Refresh 토큰은 이전과 다르고 DB 에 살아 있다
        String newToken = cookieValue(result.getResponse().getHeader(HttpHeaders.SET_COOKIE));
        assertThat(newToken).isNotEqualTo(oldToken);
        assertThat(find(newToken).isRevoked()).isFalse();

        // then: 쓴 토큰은 폐기
        assertThat(find(oldToken).isRevoked()).isTrue();
    }

    @Test
    @DisplayName("이미 쓴 토큰이 다시 오면 401 이고, 그 사용자의 다른 토큰까지 모두 폐기된다 (탈취 의심)")
    void reuseRevokesAll() throws Exception {
        // given: 정상 재발급 한 번 + 다른 기기 토큰 하나
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        String stolen = refreshTokenService.issue(user).value();
        String otherDevice = refreshTokenService.issue(user).value();
        MvcResult first = refresh(stolen).andExpect(status().isOk()).andReturn();
        String rotated = cookieValue(first.getResponse().getHeader(HttpHeaders.SET_COOKIE));

        // when: 쓴 토큰을 다시 보낸다
        refresh(stolen)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REFRESH_TOKEN_INVALID"));

        // then: 방금 받은 새 토큰과 다른 기기 토큰도 폐기
        assertThat(find(rotated).isRevoked()).isTrue();
        assertThat(find(otherDevice).isRevoked()).isTrue();
    }

    @Test
    @DisplayName("다른 사용자가 재사용 공격을 당해도 내 토큰은 그대로다")
    void reuseDoesNotAffectOthers() throws Exception {
        // given
        User victim = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        User me = userRepository.save(User.ofGoogle("sub-2", "b@example.com"));
        String victimToken = refreshTokenService.issue(victim).value();
        String myToken = refreshTokenService.issue(me).value();
        refresh(victimToken).andExpect(status().isOk());

        // when
        refresh(victimToken).andExpect(status().isUnauthorized());

        // then
        assertThat(find(myToken).isRevoked()).isFalse();
    }

    @Test
    @DisplayName("만료된 토큰은 401 이다")
    void expired() throws Exception {
        // given: 1초 전에 만료된 토큰을 직접 저장
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        String raw = "expired-token-value";
        refreshTokenRepository.save(RefreshToken.issue(user, RefreshTokenService.hash(raw), Instant.now().minusSeconds(1)));

        // when & then
        refresh(raw)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REFRESH_TOKEN_INVALID"));
    }

    @Test
    @DisplayName("쿠키가 없거나 모르는 토큰이면 401 이다")
    void missingOrUnknown() throws Exception {
        mockMvc.perform(post("/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REFRESH_TOKEN_INVALID"));

        refresh("never-issued").andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("로그아웃하면 204, 쿠키 삭제 응답, DB 에서 토큰이 지워지고 그 토큰으로는 재발급할 수 없다")
    void logout() throws Exception {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        String token = refreshTokenService.issue(user).value();
        String otherDevice = refreshTokenService.issue(user).value();

        // when
        MvcResult result = mockMvc.perform(post("/auth/logout").cookie(new Cookie(RefreshTokenCookies.NAME, token)))
                .andExpect(status().isNoContent())
                .andReturn();

        // then: 쿠키 삭제 지시 (같은 이름·경로, Max-Age=0)
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .startsWith("refresh_token=;")
                .contains("Path=/auth", "Max-Age=0");

        // then: 이 기기 토큰만 지워지고 다른 기기는 로그인 유지
        assertThat(refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(token))).isEmpty();
        assertThat(find(otherDevice).isRevoked()).isFalse();

        // then: 지운 토큰으로 재발급 → 401, 그래도 다른 기기는 영향 없음
        refresh(token).andExpect(status().isUnauthorized());
        assertThat(find(otherDevice).isRevoked()).isFalse();
    }

    @Test
    @DisplayName("쿠키 없이 로그아웃해도 204 다 (두 번 눌러도 같은 결과)")
    void logoutWithoutCookie() throws Exception {
        mockMvc.perform(post("/auth/logout")).andExpect(status().isNoContent());
    }

    private ResultActions refresh(String token) throws Exception {
        return mockMvc.perform(post("/auth/refresh").cookie(new Cookie(RefreshTokenCookies.NAME, token)));
    }

    private RefreshToken find(String raw) {
        return refreshTokenRepository.findByTokenHash(RefreshTokenService.hash(raw)).orElseThrow();
    }

    private static String cookieValue(String setCookie) {
        Matcher m = Pattern.compile("^refresh_token=([^;]+)").matcher(setCookie);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }
}
