package com.baljaguk.ybsy.domain.auth.service;

import com.baljaguk.ybsy.domain.auth.entity.RefreshToken;
import com.baljaguk.ybsy.domain.auth.repository.RefreshTokenRepository;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Refresh 토큰 발급 · 교체 · 로그아웃.
 *
 * <p>Refresh 토큰은 JWT 가 아니라 그냥 긴 무작위 문자열이다. 서버가 DB 에서 찾아 확인하므로 안에 정보를 담을 필요가 없고,
 * DB 에서 지우면(폐기) 바로 못 쓰게 만들 수 있다.
 */
@Slf4j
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
     * Refresh 토큰 교체 (/auth/refresh). 쓴 토큰은 폐기하고 새 토큰을 준다. 한 토큰은 한 번만 쓸 수 있다.
     *
     * <p>이미 폐기된 토큰이 다시 오면, 누군가 토큰을 훔쳐 먼저 썼거나 훔친 토큰을 쓰는 중이라고 본다.
     * 누가 진짜인지 서버는 알 수 없으므로 그 사용자의 모든 Refresh 토큰을 폐기해 모두 다시 로그인하게 한다.
     *
     * <p>{@code noRollbackFor}: 위 "모두 폐기"를 한 뒤 예외를 던진다. 기본 설정이면 예외 때문에 트랜잭션이 되돌려져
     * 폐기가 취소되므로, BusinessException 이 나도 커밋하게 한다. (이 메서드에서 BusinessException 을 던지는 곳은
     * 모두 그 전까지 바꾼 데이터가 그대로 남아도 되는 경우다.)
     *
     * @throws BusinessException AUTH_REFRESH_TOKEN_INVALID (없음 · 폐기됨 · 만료됨)
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public Rotated rotate(String raw) {
        Instant now = clock.instant();
        RefreshToken current = refreshTokenRepository.findByTokenHashForUpdate(hash(raw))
                .orElseThrow(RefreshTokenService::invalid);
        Long userId = current.getUser().getId();

        if (current.isRevoked()) {
            int revoked = refreshTokenRepository.revokeAllByUserId(userId, now);
            log.warn("폐기된 Refresh 토큰 재사용 감지: userId={}, 함께 폐기한 토큰 수={}", userId, revoked);
            throw invalid();
        }
        if (current.isExpired(now)) {
            throw invalid();
        }

        current.revoke(now);
        return new Rotated(userId, issue(current.getUser()));
    }

    /** 로그아웃 (/auth/logout). 없는 토큰이어도 조용히 넘어간다 (두 번 눌러도 같은 결과). */
    @Transactional
    public void delete(String raw) {
        refreshTokenRepository.deleteByTokenHash(hash(raw));
    }

    private static BusinessException invalid() {
        return new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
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

    /** 교체 결과: 누구의 토큰이었는지 + 새 토큰. */
    public record Rotated(Long userId, IssuedRefreshToken next) {
    }
}
