package com.baljaguk.ybsy.domain.user.service;

import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.user.dto.MeResponse;
import com.baljaguk.ybsy.domain.user.dto.MeUpdateRequest;
import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.domain.user.repository.UserRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final SemesterService semesterService;
    private final Clock clock;

    /** GET /me. 사용자 id 는 항상 Access 토큰에서 온 값이다 (남의 id 로 부를 길이 없다). */
    @Transactional(readOnly = true)
    public MeResponse getMe(Long userId) {
        User user = findUser(userId);
        return MeResponse.of(user, findProfile(userId), semesterService.isCurrentReady(userId));
    }

    /**
     * PATCH /me (FR-02, FR-09-1). 보낸 칸만 바꾼다. 학기 설정은 B 의 PUT /semesters/current 가 맡는다.
     * 동의 시각은 화면이 보낸 시각이 아니라 서버 시각으로, 처음 한 번만 기록한다 (원본 stamp_privacy_agreed_at 트리거).
     */
    @Transactional
    public MeResponse updateMe(Long userId, MeUpdateRequest request) {
        User user = findUser(userId);
        Profile profile = findProfile(userId);

        if (request.displayName() != null) {
            profile.changeDisplayName(request.displayName());
        }
        if (Boolean.TRUE.equals(request.privacyAgreed())) {
            profile.agreePrivacy(clock.instant());
        }
        return MeResponse.of(user, profile, semesterService.isCurrentReady(userId));
    }

    /**
     * DELETE /me 회원 탈퇴 (FR-09-2, 원본 delete_my_account).
     * users 행 하나만 지우면 profiles·refresh_tokens 와 앞으로 생길 사용자 데이터가 DB 의 ON DELETE CASCADE 로 함께 지워진다.
     * 데모 계정은 시연용이라 막는다.
     */
    @Transactional
    public void deleteMe(Long userId) {
        User user = findUser(userId);
        if (user.isDemo()) {
            throw new BusinessException(ErrorCode.USER_DEMO_ACCOUNT_CANNOT_DELETE);
        }
        userRepository.delete(user);
        log.info("회원 탈퇴: userId={}", userId); // 이메일 등 개인정보는 남기지 않는다
    }

    /**
     * 토큰은 맞는데 사용자가 없다 = 탈퇴 직후 아직 만료 전인 Access 토큰. 401 이 아니라 404 로 응답한다.
     * (토큰 자체는 정상이라 재발급을 시도하게 하는 401 보다, "그런 사용자 없음"이 맞다. 재발급도 Refresh 토큰이 지워져 실패한다.)
     */
    private User findUser(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private Profile findProfile(Long userId) {
        return profileRepository.findByUserId(userId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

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
        createProfileWithFirstSemester(user, googleName);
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
            createProfileWithFirstSemester(user, displayName);
            return user;
        });
    }

    /**
     * 가입 처리의 공통 부분: 프로필 + 첫 학기 + "지금 보는 학기" 지정 (원본 handle_new_user + create_first_semester 트리거).
     *
     * <p>B 의 {@code SemesterService.createFirstSemester} 는 이 트랜잭션에 참여한다(REQUIRED). 그래서 학기 생성이
     * 실패하면 users·profiles 생성도 함께 취소되어, "학기 없는 사용자"가 생기지 않는다.
     * profiles 는 A 테이블이라 현재 학기 지정은 B 가 아니라 여기서 한다 (PR #8 호출 계약).
     */
    private void createProfileWithFirstSemester(User user, String displayName) {
        Profile profile = profileRepository.save(Profile.createFor(user, displayName));
        Long semesterId = semesterService.createFirstSemester(user.getId());
        profile.changeCurrentSemester(semesterId); // 변경 감지: 트랜잭션이 끝날 때 UPDATE profiles
    }
}
