package com.baljaguk.ybsy.domain.semester.service;

import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 학기 관리. 원본 SQL 함수 create_first_semester, switch_semester, start_next_semester 등을 옮긴다.
 * 클래스 기본은 읽기 전용 트랜잭션이고, 쓰는 메서드에만 {@code @Transactional} 을 따로 붙인다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SemesterService {

    private final SemesterRepository semesterRepository;

    /**
     * 가입 직후 첫 학기를 만든다 (원본 트리거 create_first_semester, FR-01-6).
     *
     * <p><b>호출 계약 (A: 가입 처리)</b>
     * <ul>
     *   <li><b>입력</b>: 방금 만든 사용자의 id. users 행이 이미 저장돼 있어야 한다(FK).</li>
     *   <li><b>출력</b>: 만든 학기의 id. 개강일·요일별 시간은 비어 있고, 시험 주차는 8·15, 공부 성향은 꾸준형(원본 기본값)이다.</li>
     *   <li><b>트랜잭션</b>: 전파 REQUIRED(기본값). 가입 트랜잭션 안에서 부르면 그 트랜잭션에 참여한다.
     *       그래서 여기서 실패하면 users·profiles 생성도 함께 취소된다(원본 트리거와 같은 원자성).</li>
     *   <li><b>현재 학기 지정은 호출한 쪽이 한다</b>: profiles 는 A 테이블이라 여기서 고치지 않는다.
     *       돌려받은 id 로 {@code profile.changeCurrentSemester(id)} 를 불러야 한다.</li>
     *   <li><b>예외</b>: 그 사용자에게 학기가 이미 있으면 {@link IllegalStateException}.
     *       첫 로그인(가입)에서 한 번만 부르라는 뜻이다. 사용자 입력 오류가 아니라 호출 코드의 버그라
     *       {@code BusinessException} 이 아니다.</li>
     * </ul>
     *
     * <pre>{@code
     * // A: UserService.signUp 안 (가입 트랜잭션)
     * User user = userRepository.save(User.ofGoogle(sub, email));
     * Profile profile = profileRepository.save(Profile.createFor(user));
     * Long semesterId = semesterService.createFirstSemester(user.getId());
     * profile.changeCurrentSemester(semesterId);
     * }</pre>
     *
     * @param userId 방금 가입한 사용자 id
     * @return 만든 학기 id
     * @throws IllegalStateException 이미 학기가 있는 사용자
     */
    @Transactional
    public Long createFirstSemester(Long userId) {
        if (semesterRepository.existsByUserId(userId)) {
            throw new IllegalStateException("이미 학기가 있는 사용자입니다. 첫 학기는 가입할 때만 만듭니다. userId=" + userId);
        }
        return semesterRepository.save(Semester.empty(userId)).getId();
    }
}
