package com.baljaguk.ybsy.domain.auth.controller;

import com.baljaguk.ybsy.domain.auth.service.AuthProperties;
import com.baljaguk.ybsy.domain.auth.service.RefreshTokenService.IssuedRefreshToken;
import java.time.Clock;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Refresh 토큰 쿠키를 만든다.
 *
 * <ul>
 *   <li>HttpOnly: 자바스크립트(document.cookie)로 읽을 수 없다. 화면에 악성 스크립트가 끼어도(XSS) 토큰을 훔쳐 가지 못한다.</li>
 *   <li>Secure: HTTPS 로만 보낸다. 브라우저는 localhost 는 예외로 http 도 허용한다.</li>
 *   <li>Path=/auth: 로그인·재발급·로그아웃 요청에만 붙어 간다. 다른 API 요청에는 실리지 않는다.</li>
 *   <li>SameSite: 다른 사이트에서 몰래 보낸 요청에 쿠키가 붙는 것을 막는다(CSRF). 설정값은 {@link AuthProperties}.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookies {

    public static final String NAME = "refresh_token";
    private static final String PATH = "/auth";

    private final AuthProperties authProperties;
    private final Clock clock;

    public ResponseCookie create(IssuedRefreshToken token) {
        Duration maxAge = Duration.between(clock.instant(), token.expiresAt());
        return base(token.value()).maxAge(maxAge).build();
    }

    /** 로그아웃: 같은 이름·경로로 Max-Age=0 을 보내면 브라우저가 쿠키를 지운다. */
    public ResponseCookie expire() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(true)
                .path(PATH)
                .sameSite(authProperties.refreshCookieSameSite());
    }
}
