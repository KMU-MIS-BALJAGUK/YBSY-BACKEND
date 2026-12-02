package com.baljaguk.ybsy.domain.auth.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 로그인 유지 설정 ({@code app.auth.*}).
 *
 * @param refreshTokenTtl       Refresh 토큰 유효 기간
 * @param refreshCookieSameSite Refresh 쿠키의 SameSite (Lax · Strict · None)
 */
@ConfigurationProperties(prefix = "app.auth")
public record AuthProperties(Duration refreshTokenTtl, String refreshCookieSameSite) {

    public AuthProperties {
        if (refreshTokenTtl == null) {
            refreshTokenTtl = Duration.ofDays(14);
        }
        if (refreshCookieSameSite == null || refreshCookieSameSite.isBlank()) {
            refreshCookieSameSite = "Lax";
        }
    }
}
