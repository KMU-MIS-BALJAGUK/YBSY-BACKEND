package com.baljaguk.ybsy.domain.user.service;

import com.baljaguk.ybsy.domain.user.entity.Profile;
import com.baljaguk.ybsy.domain.user.repository.ProfileRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "지금 보고 있는 학기"(profiles.current_semester_id) 읽기·바꾸기. B(학기)가 학기 목록·전환에서 쓴다.
 *
 * <p>UserService 에 두지 않고 따로 뺀 이유: 가입 처리(UserService)가 첫 학기를 만들려고 SemesterService 를 부르는데,
 * SemesterService 가 다시 UserService 를 부르면 두 빈이 서로를 필요로 하는 순환 의존이 되어 서버가 뜨지 않는다.
 * 이 클래스는 ProfileRepository 만 쓰므로 어느 쪽에서 불러도 순환이 생기지 않는다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CurrentSemesterService {

    private final ProfileRepository profileRepository;

    /** 지금 학기 id. 가입 처리 중 첫 학기가 만들어지기 전에만 null 이다. */
    public Long get(Long userId) {
        return findProfile(userId).getCurrentSemesterId();
    }

    /** 쓰기 트랜잭션에서 학기 행보다 프로필을 먼저 잠근다. 첫 학기 지정 전에는 null을 반환한다. */
    @Transactional
    public Long getForUpdate(Long userId) {
        return profileRepository.findLockedByUserId(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND))
                .getCurrentSemesterId();
    }

    /** 지금 학기를 바꾼다. 그 학기가 이 사용자의 것인지는 부르는 쪽(SemesterService)이 먼저 확인한다. */
    @Transactional
    public void change(Long userId, Long semesterId) {
        findProfile(userId).changeCurrentSemester(semesterId);
    }

    /** 프로필이 없다 = 탈퇴 직후 남은 Access 토큰. UserService 와 같이 404 로 응답한다. */
    private Profile findProfile(Long userId) {
        return profileRepository.findByUserId(userId).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
