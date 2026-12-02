package com.baljaguk.ybsy.global.security.jwt;

import java.time.Instant;

/**
 * 발급한 Access JWT.
 *
 * @param value     JWT 문자열. 프론트는 이것을 {@code Authorization: Bearer <value>} 로 보낸다.
 * @param expiresAt 만료 시각. 프론트가 만료 전에 /auth/refresh 를 부를 때 쓴다.
 */
public record AccessToken(String value, Instant expiresAt) {
}
