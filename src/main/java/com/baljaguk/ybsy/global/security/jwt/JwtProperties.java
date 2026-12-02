package com.baljaguk.ybsy.global.security.jwt;

import java.time.Duration;
import java.util.Base64;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Access JWT 설정 ({@code app.jwt.*}).
 *
 * @param secret         HS256 서명 키. Base64 문자열이고, 디코딩하면 32바이트(256비트) 이상이어야 한다.
 * @param issuer         토큰 발급자(iss). 검증할 때 이 값이 아니면 거부한다.
 * @param accessTokenTtl Access 토큰 유효 시간
 */
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(String secret, String issuer, Duration accessTokenTtl) {

    /** HS256 은 키가 256비트 이상이어야 안전하다 (RFC 7518 3.2). */
    private static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET 환경변수가 없습니다. .env.example 을 참고하세요.");
        }
        if (Base64.getDecoder().decode(secret).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET 은 디코딩 후 " + MIN_SECRET_BYTES + "바이트 이상이어야 합니다.");
        }
        if (issuer == null || issuer.isBlank()) {
            issuer = "ybsy";
        }
        if (accessTokenTtl == null) {
            accessTokenTtl = Duration.ofMinutes(30);
        }
    }

    public byte[] secretBytes() {
        return Base64.getDecoder().decode(secret);
    }
}
