package com.baljaguk.ybsy.domain.user.repository;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

    /** GET·PATCH /me: 현재 로그인한 사용자의 프로필. */
    Optional<Profile> findByUserId(Long userId);

    /** 학기 전환과 계획 등록은 현재 학기 ID를 읽는 시점부터 같은 프로필을 잠근다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Profile> findLockedByUserId(Long userId);
}
