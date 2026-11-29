package com.baljaguk.ybsy.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

/** Spring 없이 도는 단위 테스트. 시각은 고정 Clock 으로 조절한다. */
class JwtTokenProviderTest {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
    private static final String SECRET = base64("test-only-secret-key-for-ybsy-unit-tests!!");
    private static final String OTHER_SECRET = base64("another-secret-key-that-is-long-enough!!!!");
    private static final Duration TTL = Duration.ofMinutes(30);

    @Test
    @DisplayName("발급한 토큰을 검증하면 사용자 id 가 나온다")
    void issueAndParse() {
        // given
        JwtTokenProvider provider = provider(SECRET, "ybsy", NOW);

        // when
        AccessToken token = provider.issue(42L);

        // then
        assertThat(provider.parseUserId(token.value())).isEqualTo(42L);
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(TTL));
    }

    @Test
    @DisplayName("만료 시각이 지난 토큰은 거부한다")
    void rejectExpired() {
        // given: 지금 발급
        String token = provider(SECRET, "ybsy", NOW).issue(42L).value();

        // when: 31분 뒤 + 허용 오차 60초를 넘긴 시점에 검증
        JwtTokenProvider later = provider(SECRET, "ybsy", NOW.plus(TTL).plusSeconds(61));

        // then
        assertThatThrownBy(() -> later.parseUserId(token)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("다른 키로 서명된 토큰은 거부한다")
    void rejectWrongKey() {
        // given
        String forged = provider(OTHER_SECRET, "ybsy", NOW).issue(42L).value();

        // when & then
        assertThatThrownBy(() -> provider(SECRET, "ybsy", NOW).parseUserId(forged))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("본문을 바꿔치기한 토큰은 서명이 맞지 않아 거부한다")
    void rejectTampered() {
        // given: 42번 사용자의 토큰에서 본문(가운데 부분)만 1번 사용자의 것으로 바꾼다
        JwtTokenProvider provider = provider(SECRET, "ybsy", NOW);
        String[] mine = provider.issue(42L).value().split("\\.");
        String[] victim = provider.issue(1L).value().split("\\.");
        String tampered = mine[0] + "." + victim[1] + "." + mine[2];

        // when & then
        assertThatThrownBy(() -> provider.parseUserId(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("발급자(iss)가 다른 토큰은 거부한다")
    void rejectWrongIssuer() {
        // given
        String token = provider(SECRET, "someone-else", NOW).issue(42L).value();

        // when & then
        assertThatThrownBy(() -> provider(SECRET, "ybsy", NOW).parseUserId(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("32바이트보다 짧은 키는 설정 단계에서 거부한다")
    void rejectShortSecret() {
        assertThatThrownBy(() -> new JwtProperties(base64("too-short"), "ybsy", TTL))
                .isInstanceOf(IllegalStateException.class);
    }

    private static JwtTokenProvider provider(String secret, String issuer, Instant now) {
        return new JwtTokenProvider(
                new JwtProperties(secret, issuer, TTL),
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private static String base64(String raw) {
        return Base64.getEncoder().encodeToString(raw.getBytes());
    }
}
