package com.baljaguk.ybsy.domain.auth.dto;

import com.baljaguk.ybsy.global.security.jwt.AccessToken;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 로그인·재발급 응답. Refresh 토큰은 본문이 아니라 HttpOnly 쿠키로 간다. */
public record TokenResponse(
        @Schema(description = "Access JWT. Authorization: Bearer <값> 으로 보낸다")
        String accessToken,

        @Schema(description = "Access JWT 만료 시각 (UTC)")
        Instant accessTokenExpiresAt
) {

    public static TokenResponse from(AccessToken accessToken) {
        return new TokenResponse(accessToken.value(), accessToken.expiresAt());
    }
}
