package com.baljaguk.ybsy.domain.studylog.service;

import com.baljaguk.ybsy.domain.certificate.service.CertificateService;
import com.baljaguk.ybsy.domain.plan.service.PlanQueryService;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.domain.studylog.dto.StudyLogResponse;
import com.baljaguk.ybsy.domain.studylog.dto.StudyLogSaveRequest;
import com.baljaguk.ybsy.domain.studylog.entity.StudyLog;
import com.baljaguk.ybsy.domain.studylog.repository.StudyLogRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 실제로 공부한 시간 기록 (원본 logs.ts, study_logs). 항상 내 지금 학기 기록만 다룬다. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StudyLogService {

    private final StudyLogRepository studyLogRepository;
    private final SemesterService semesterService;
    private final PlanQueryService planQueryService;
    private final CertificateService certificateService;

    /** 기록 목록 (GET /logs). from·to 를 생략하면 그쪽 끝을 제한하지 않는다. 둘 다 없으면 지금 학기 전체 (원본과 같음). */
    public List<StudyLogResponse> list(Long userId, LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "조회 시작일은 종료일보다 늦을 수 없습니다.");
        }
        Long semesterId = semesterService.currentForPlans(userId).id();
        return studyLogRepository.findAllInPeriod(userId, semesterId, from, to).stream()
                .map(StudyLogResponse::from)
                .toList();
    }

    /**
     * 기록 저장 (PUT /logs). 같은 날 같은 일의 기록이 있으면 시간을 덮어쓰고, 없으면 새로 만든다.
     *
     * <p>먼저 학기 행을 잠가 같은 사용자의 저장 요청을 순서대로 처리한다. 잠그지 않으면 두 요청이 모두 "없음"을 보고
     * 둘 다 넣으려다 하나가 UNIQUE 오류로 실패한다. READ_COMMITTED 는 잠금을 기다리는 동안 커밋된 기록을 보기 위한 것이다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public StudyLogResponse save(Long userId, StudyLogSaveRequest request) {
        Long semesterId = semesterService.lockCurrentForPlans(userId).id();
        checkTarget(userId, semesterId, request);

        Optional<StudyLog> existing = request.planId() != null
                ? studyLogRepository.findByUserIdAndSemesterIdAndPlanIdAndStudyDate(
                        userId, semesterId, request.planId(), request.date())
                : studyLogRepository.findByUserIdAndSemesterIdAndCertificateIdAndStudyDate(
                        userId, semesterId, request.certificateId(), request.date());
        if (existing.isPresent()) {
            existing.get().changeHours(request.hours()); // 변경 감지: 트랜잭션이 끝날 때 UPDATE
            return StudyLogResponse.from(existing.get());
        }
        return StudyLogResponse.from(studyLogRepository.save(StudyLog.create(
                userId, semesterId, request.planId(), request.certificateId(), request.date(), request.hours())));
    }

    /** 기록 삭제 (DELETE /logs/{id}). 남의 기록이나 다른 학기 기록은 404. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long userId, Long id) {
        Long semesterId = semesterService.lockCurrentForPlans(userId).id();
        studyLogRepository.delete(studyLogRepository.findByIdAndUserIdAndSemesterId(id, userId, semesterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND)));
    }

    /** 계획은 내 지금 학기 것, 자격증은 공용이거나 내가 추가한 것만. 아니면 존재를 드러내지 않고 404. */
    private void checkTarget(Long userId, Long semesterId, StudyLogSaveRequest request) {
        boolean usable = request.planId() != null
                ? planQueryService.exists(userId, semesterId, request.planId())
                : certificateService.isVisible(userId, request.certificateId());
        if (!usable) {
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }
}
