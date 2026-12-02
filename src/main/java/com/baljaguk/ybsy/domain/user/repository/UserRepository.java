package com.baljaguk.ybsy.domain.user.repository;

import com.baljaguk.ybsy.domain.user.entity.User;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    /** Google 로그인: id_token 의 sub 로 기존 사용자를 찾는다. 없으면 첫 로그인(가입). */
    Optional<User> findByGoogleSub(String googleSub);

    /** 데모 로그인: 데모 계정은 googleSub 가 없어서 이메일로 찾는다. */
    Optional<User> findByEmail(String email);
}
