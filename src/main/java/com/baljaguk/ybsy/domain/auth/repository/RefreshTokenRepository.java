package com.baljaguk.ybsy.domain.auth.repository;

import com.baljaguk.ybsy.domain.auth.entity.RefreshToken;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** 해시로 토큰을 찾는다 (잠금 없음). 재발급에는 아래 findByTokenHashForUpdate 를 쓴다. */
    Optional<RefreshToken> findByTokenHash(String tokenHash);

    /**
     * /auth/refresh 전용: 찾으면서 그 행을 잠근다 (MySQL {@code SELECT ... FOR UPDATE}).
     * 같은 토큰으로 재발급 요청이 동시에 두 번 오면, 잠금이 없을 때 둘 다 "아직 안 쓴 토큰"으로 보고 새 토큰을 두 개 만든다.
     * 잠그면 두 번째 요청은 첫 번째 트랜잭션이 끝날 때까지 기다렸다가 "이미 쓴 토큰"을 보게 된다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM RefreshToken t WHERE t.tokenHash = :tokenHash")
    Optional<RefreshToken> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    /** 로그아웃: 행을 지운다. 지운 토큰이 다시 오면 "없는 토큰"이라 401 만 나고, 다른 기기까지 로그아웃되지는 않는다. */
    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.tokenHash = :tokenHash")
    int deleteByTokenHash(@Param("tokenHash") String tokenHash);

    /**
     * 만료된 토큰을 지운다. 폐기됐지만 아직 만료 전인 토큰은 남긴다. 그 토큰이 다시 오면 탈취로 감지해야 하기 때문이다.
     *
     * @return 지운 토큰 수
     */
    @Modifying
    @Query("DELETE FROM RefreshToken t WHERE t.expiresAt < :now")
    int deleteAllExpired(@Param("now") Instant now);

    /**
     * 한 사용자의 아직 살아 있는 토큰을 모두 폐기한다.
     * 이미 폐기된 토큰이 다시 쓰이면(탈취 의심) 그 사용자의 모든 기기를 로그아웃시킬 때 쓴다.
     * 토큰을 하나씩 읽어 revoke() 하는 대신 UPDATE 한 번으로 처리하려고 JPQL 로 직접 쓴다.
     * 이미 폐기된 토큰은 조건(revokedAt IS NULL)으로 건너뛰어 처음 폐기 시각을 지킨다 (RefreshToken.revoke 와 같은 규칙).
     *
     * @return 폐기한 토큰 수
     */
    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE RefreshToken t
               SET t.revokedAt = :now
             WHERE t.user.id = :userId
               AND t.revokedAt IS NULL
            """)
    int revokeAllByUserId(@Param("userId") Long userId, @Param("now") Instant now);
}
