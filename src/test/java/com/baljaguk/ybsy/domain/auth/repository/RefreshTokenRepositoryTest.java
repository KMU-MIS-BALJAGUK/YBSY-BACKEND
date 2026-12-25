package com.baljaguk.ybsy.domain.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.baljaguk.ybsy.domain.auth.entity.RefreshToken;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.config.JpaAuditingConfig;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE) // application-test.yml 의 H2(MySQL 모드)를 그대로 쓴다
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class) // createdAt·updatedAt 자동 채우기. DataJpaTest 는 우리가 만든 설정 클래스를 자동으로 안 읽는다
class RefreshTokenRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @Autowired
    private UserRepository userRepository;

    @Test
    @DisplayName("만료된 토큰만 지우고, 폐기됐어도 만료 전인 토큰은 재사용 감지를 위해 남긴다")
    void deleteAllExpired() {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        refreshTokenRepository.save(RefreshToken.issue(user, "expired", NOW.minusSeconds(1)));
        refreshTokenRepository.save(RefreshToken.issue(user, "alive", NOW.plusSeconds(1)));
        RefreshToken revoked = RefreshToken.issue(user, "revoked", NOW.plusSeconds(1));
        revoked.revoke(NOW.minusSeconds(10));
        refreshTokenRepository.save(revoked);

        // when
        int deleted = refreshTokenRepository.deleteAllExpired(NOW);

        // then
        assertThat(deleted).isEqualTo(1);
        assertThat(refreshTokenRepository.findByTokenHash("expired")).isEmpty();
        assertThat(refreshTokenRepository.findByTokenHash("alive")).isPresent();
        assertThat(refreshTokenRepository.findByTokenHash("revoked")).isPresent();
    }

    @Test
    @DisplayName("해시로 저장한 토큰을 같은 해시로 찾을 수 있다")
    void findByTokenHash() {
        // given
        User user = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        refreshTokenRepository.save(RefreshToken.issue(user, "hash-1", NOW.plus(14, ChronoUnit.DAYS)));

        // when & then
        assertThat(refreshTokenRepository.findByTokenHash("hash-1")).isPresent();
        assertThat(refreshTokenRepository.findByTokenHash("no-such-hash")).isEmpty();
    }

    @Test
    @DisplayName("한 사용자의 토큰을 모두 폐기해도 다른 사용자 토큰과 이미 폐기된 토큰의 시각은 그대로다")
    void revokeAllByUserId() {
        // given
        User me = userRepository.save(User.ofGoogle("sub-1", "a@example.com"));
        User other = userRepository.save(User.ofGoogle("sub-2", "b@example.com"));
        Instant expiresAt = NOW.plus(14, ChronoUnit.DAYS);
        Instant earlier = NOW.minus(1, ChronoUnit.HOURS);

        RefreshToken alive = refreshTokenRepository.save(RefreshToken.issue(me, "mine-alive", expiresAt));
        RefreshToken alreadyRevoked = RefreshToken.issue(me, "mine-revoked", expiresAt);
        alreadyRevoked.revoke(earlier);
        refreshTokenRepository.save(alreadyRevoked);
        RefreshToken othersToken = refreshTokenRepository.save(RefreshToken.issue(other, "other", expiresAt));

        // when
        int count = refreshTokenRepository.revokeAllByUserId(me.getId(), NOW);

        // then
        assertThat(count).isEqualTo(1);
        assertThat(refreshTokenRepository.findById(alive.getId()).orElseThrow().getRevokedAt()).isEqualTo(NOW);
        assertThat(refreshTokenRepository.findById(alreadyRevoked.getId()).orElseThrow().getRevokedAt()).isEqualTo(earlier);
        assertThat(refreshTokenRepository.findById(othersToken.getId()).orElseThrow().isRevoked()).isFalse();
    }
}
