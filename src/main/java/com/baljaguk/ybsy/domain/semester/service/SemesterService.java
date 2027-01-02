package com.baljaguk.ybsy.domain.semester.service;

import com.baljaguk.ybsy.domain.certificate.service.UserCertificateQueryService;
import com.baljaguk.ybsy.domain.plan.service.PlanQueryService;
import com.baljaguk.ybsy.domain.plan.service.PlanWeekRecalculationService;
import com.baljaguk.ybsy.domain.semester.dto.SemesterResponse;
import com.baljaguk.ybsy.domain.semester.dto.SemesterSettingsRequest;
import com.baljaguk.ybsy.domain.semester.dto.SemesterSettingsResponse;
import com.baljaguk.ybsy.domain.semester.entity.DailyHours;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.repository.SemesterRepository;
import com.baljaguk.ybsy.domain.studylog.service.StudyLogQueryService;
import com.baljaguk.ybsy.domain.user.service.CurrentSemesterService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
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
    private final PlanQueryService planQueryService;
    private final UserCertificateQueryService userCertificateQueryService;
    private final PlanWeekRecalculationService planWeeks;
    private final StudyLogQueryService studyLogQueryService;
    // 지금 학기(profiles, A 테이블)는 user 도메인 서비스로만 다룬다. UserService 가 아닌 이유는 CurrentSemesterService 주석 참고.
    private final CurrentSemesterService currentSemesterService;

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

    /**
     * 지금 학기의 설정(개강일·요일별 시간)을 마쳤는지. A 의 {@code GET /me} 가 온보딩 완료 여부를 정할 때 쓴다 (FR-01-11).
     * 지금 학기가 없으면 false.
     */
    public boolean isCurrentReady(Long userId) {
        Long currentId = currentSemesterService.get(userId);
        return currentId != null
                && semesterRepository.findByIdAndUserId(currentId, userId).filter(Semester::isReady).isPresent();
    }

    /**
     * 학기 목록 (GET /semesters). 개강일 순, 설정 중인 학기는 맨 뒤.
     * 지금 보고 있는 학기에 {@code current = true} 를 붙여, 프론트가 /me 를 따로 부르지 않아도 고른 학기를 표시할 수 있게 한다.
     */
    public List<SemesterResponse> getMySemesters(Long userId) {
        Long currentId = currentSemesterService.get(userId);
        return semesterRepository.findAllByUserIdInDisplayOrder(userId).stream()
                .map(semester -> SemesterResponse.of(semester, semester.getId().equals(currentId)))
                .toList();
    }

    /**
     * 학기 전환 (POST /semesters/{id}/switch, 원본 switch_semester).
     *
     * <ol>
     *   <li>고른 학기가 내 것이 아니거나 없으면 404 {@code SEMESTER_NOT_FOUND} (원본 P0041). 존재 여부를 드러내지 않는다.</li>
     *   <li>지금 학기를 고른 학기로 바꾼다.</li>
     *   <li>떠나는 학기가 빈 학기면 지운다. "다음 학기 시작"을 눌렀다가 설정하지 않고 돌아온 경우다.</li>
     * </ol>
     * 한 트랜잭션이라 중간에 실패하면 지금 학기도 바뀌지 않는다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void switchSemester(Long userId, Long targetId) {
        Long leavingId = currentSemesterService.getForUpdate(userId);
        Semester target = semesterRepository.findByIdAndUserId(targetId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.SEMESTER_NOT_FOUND));

        currentSemesterService.change(userId, target.getId());
        deleteIfEmptyDraft(userId, leavingId, target.getId());
    }

    /**
     * 다음 학기 시작 (POST /semesters, 원본 start_next_semester).
     *
     * <ol>
     *   <li>지금 학기 설정 중 시험 주차·공부 성향·요일별 시간을 이어 쓴 새 학기를 만든다. 개강일만 비운다.</li>
     *   <li>새 학기를 지금 학기로 바꾼다.</li>
     *   <li>떠나는 학기가 빈 학기면 지운다 (학기 전환과 같은 규칙). "다음 학기 시작"을 연달아 눌러도 빈 학기가 쌓이지 않는다.</li>
     * </ol>
     *
     * @return 새 학기 ({@code current = true})
     * @throws BusinessException SEMESTER_NOT_FOUND 지금 학기가 없음
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SemesterResponse startNextSemester(Long userId) {
        Semester current = findCurrent(userId, true);
        Semester next = semesterRepository.save(Semester.nextOf(current));

        currentSemesterService.change(userId, next.getId());
        deleteIfEmptyDraft(userId, current.getId(), next.getId());
        return SemesterResponse.of(next, true);
    }

    /**
     * 지금 학기 설정 수정 (PUT /semesters/current, 원본 profiles.update + sync_current_semester 트리거).
     * 원본은 profiles 에 설정을 두고 트리거로 학기 행에 복사했지만, 이 서버는 설정을 semesters 에만 둬서 바로 저장한다.
     *
     * 날짜 기반 계획은 같은 트랜잭션에서 주차를 갱신한다. 학기 밖 계획은 유지하고 응답으로 알린다.
     *
     * @return 바뀐 지금 학기 ({@code current = true})
     * @throws BusinessException SEMESTER_NOT_FOUND 지금 학기가 없음 (가입 처리 중이거나 데이터가 어긋난 경우)
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SemesterSettingsResponse updateCurrentSettings(Long userId, SemesterSettingsRequest request) {
        Semester current = findCurrent(userId, true);
        boolean startChanged = !Objects.equals(current.getSemesterStart(), request.semesterStart());

        current.changeSettings(request.semesterStart(), request.midtermWeek(), request.finalWeek(),
                request.studyStyle(), request.dailyHours()); // 변경 감지: 트랜잭션이 끝날 때 UPDATE semesters
        var result = startChanged ? planWeeks.recalculate(userId, current.getId(), request.semesterStart())
                : PlanWeekRecalculationService.Result.unchanged();
        return SemesterSettingsResponse.of(current, result);
    }

    /** 지금 학기에서 떠난 학기({@code leavingId})가 빈 학기면 지운다. 새로 고른 학기와 같으면 그대로 둔다. */
    private void deleteIfEmptyDraft(Long userId, Long leavingId, Long newCurrentId) {
        if (leavingId == null || leavingId.equals(newCurrentId)) {
            return;
        }
        semesterRepository.findLockedByIdAndUserId(leavingId, userId)
                .filter(this::isEmptyDraft)
                .ifPresent(semesterRepository::delete);
    }

    /** 학기 파일의 시험 주차·요일별 시간을 지금 학기에 넣는다. 개강일이 그대로라 계획 주차는 다시 계산하지 않는다. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void applyImportedSettings(Long userId, int midtermWeek, int finalWeek, DailyHours dailyHours) {
        findCurrent(userId, true).applyImportedSettings(midtermWeek, finalWeek, dailyHours);
    }

    /** 계획 목록은 현재 학기가 본인 소유인지 확인한 후 조회한다. */
    public SemesterResponse currentForPlans(Long userId) {
        return SemesterResponse.of(findCurrent(userId, false), true);
    }

    /** 계획 등록 트랜잭션이 끝날 때까지 해당 학기 행을 잠근다. */
    @Transactional
    public SemesterResponse lockCurrentForPlans(Long userId) {
        return SemesterResponse.of(findCurrent(userId, true), true);
    }

    private Semester findCurrent(Long userId, boolean lock) {
        Long id = lock ? currentSemesterService.getForUpdate(userId) : currentSemesterService.get(userId);
        if (id == null) throw new BusinessException(ErrorCode.SEMESTER_NOT_FOUND);
        return (lock ? semesterRepository.findLockedByIdAndUserId(id, userId)
                     : semesterRepository.findByIdAndUserId(id, userId))
                .orElseThrow(() -> new BusinessException(ErrorCode.SEMESTER_NOT_FOUND));
    }

    private boolean isEmptyDraft(Semester semester) {
        return !semester.hasStartDate() && !planQueryService.hasPlans(semester.getUserId(), semester.getId())
                && !userCertificateQueryService.hasSelections(semester.getUserId(), semester.getId())
                && !studyLogQueryService.hasLogs(semester.getUserId(), semester.getId());
    }
}
