package com.baljaguk.ybsy.domain.user.repository;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<Profile, Long> {

    /** GET·PATCH /me: 현재 로그인한 사용자의 프로필. */
    Optional<Profile> findByUserId(Long userId);
}
