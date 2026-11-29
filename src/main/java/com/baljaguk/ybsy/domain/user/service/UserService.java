package com.baljaguk.ybsy.domain.user.service;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;

    /**
     * Google 로그인한 사람을 찾고, 처음이면 가입시킨다.
     * 원본에서는 Supabase Auth 가 auth.users 를 만들고 handle_new_user 트리거가 profiles 를 만들었다.
     * 여기서는 users·profiles 를 한 트랜잭션에서 같이 만든다. 둘 중 하나만 생기는 일이 없다.
     *
     * @param googleName Google 프로필 이름. 처음 가입할 때만 표시 이름으로 쓴다 (FR-01-10).
     *                   다시 로그인할 때는 쓰지 않는다. 사용자가 직접 바꾼 이름을 덮어쓰지 않으려고.
     */
    @Transactional
    public User findOrCreateGoogleUser(String googleSub, String email, String googleName) {
        return userRepository.findByGoogleSub(googleSub)
                .map(user -> {
                    if (!user.getEmail().equals(email)) {
                        user.updateEmail(email); // 변경 감지: 트랜잭션이 끝날 때 UPDATE 가 나간다
                    }
                    return user;
                })
                .orElseGet(() -> signUp(googleSub, email, googleName));
    }

    private User signUp(String googleSub, String email, String googleName) {
        if (userRepository.findByEmail(email).isPresent()) {
            // 같은 이메일인데 Google sub 가 다르다 = 다른 Google 계정. 계정을 합치지 않고 막는다.
            throw new BusinessException(ErrorCode.AUTH_EMAIL_ALREADY_USED);
        }
        User user = userRepository.save(User.ofGoogle(googleSub, email));
        profileRepository.save(Profile.createFor(user, googleName));
        // TODO(B 와 계약): 첫 학기 생성 — SemesterService.createFirstSemester(user) 가 생기면 여기서 부른다.
        //  원본 handle_new_user 가 프로필과 함께 첫 학기를 만들었다. (docs/MIGRATION.md 2장 A "Google 로그인")
        return user;
    }

    /**
     * 데모 로그인 (local·dev 전용, FR-01-7). 데모 이메일(@hakgi.test)로 찾고, 없으면 만든다.
     * Google 가입과 똑같이 users·profiles 를 한 트랜잭션에서 만든다.
     *
     * @param displayName 처음 만들 때만 쓰는 표시 이름. 이미 있는 계정이면 무시한다.
     * @throws IllegalArgumentException 데모 도메인이 아닌 이메일 (DTO 검증을 통과했다면 일어나지 않는다)
     */
    @Transactional
    public User findOrCreateDemoUser(String email, String displayName) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            User user = userRepository.save(User.ofDemo(email));
            profileRepository.save(Profile.createFor(user, displayName));
            // TODO(B 와 계약): 첫 학기 생성 — Google 가입(signUp)과 같이 연결한다.
            return user;
        });
    }
}
