package com.baljaguk.ybsy.domain.auth.service;

import com.baljaguk.ybsy.domain.auth.entity.RefreshToken;
import com.baljaguk.ybsy.domain.auth.repository.RefreshTokenRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh 토큰 발급. (재발급·폐기는 /auth/refresh·/auth/logout 에서 추가)
 *
 * <p>Refresh 토큰은 JWT 가 아니라 그냥 긴 무작위 문자열이다. 서버가 DB 에서 찾아 확인하므로 안에 정보를 담을 필요가 없고,
 * DB 에서 지우면(폐기) 바로 못 쓰게 만들 수 있다.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final int TOKEN_BYTES = 32; // 256비트: 맞힐 수 없을 만큼 길다

    private final SecureRandom secureRandom = new SecureRandom();
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuthProperties authProperties;
    private final Clock clock;

    /** 새 Refresh 토큰을 만들어 해시만 DB 에 저장하고, 원문은 쿠키로 보내도록 돌려준다. */
    @Transactional
    public IssuedRefreshToken issue(User user) {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = clock.instant().plus(authProperties.refreshTokenTtl());

        refreshTokenRepository.save(RefreshToken.issue(user, hash(raw), expiresAt));
        return new IssuedRefreshToken(raw, expiresAt);
    }

    /**
     * SHA-256 → 16진수 64글자 (refresh_tokens.token_hash 길이와 같다).
     * DB 가 유출돼도 해시로는 원래 토큰을 알아낼 수 없다. 토큰 자체가 충분히 긴 무작위 값이라 비밀번호처럼 느린 해시(bcrypt)는 필요 없다.
     */
    public static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 을 쓸 수 없습니다", e); // 모든 JVM 이 지원하므로 일어나지 않는다
        }
    }

    /** @param value 쿠키에 넣을 원문. DB 에는 없다 */
    public record IssuedRefreshToken(String value, Instant expiresAt) {
    }
}
