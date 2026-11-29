package com.baljaguk.ybsy.domain.auth.repository;

import com.baljaguk.ybsy.domain.auth.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** /auth/refresh·/auth/logout: 쿠키로 받은 토큰을 해시해서 찾는다. */
    Optional<RefreshToken> findByTokenHash(String tokenHash);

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
