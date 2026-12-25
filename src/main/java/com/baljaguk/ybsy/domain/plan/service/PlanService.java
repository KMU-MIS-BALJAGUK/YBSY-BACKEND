package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanPeriod;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.domain.semester.service.SemesterService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PlanService {
    private static final int MAX_PLANS = 30;
    private final PlanRepository planRepository;
    private final SemesterService semesterService;

    public List<PlanResponse> list(Long userId) {
        Long semesterId = semesterService.currentForPlans(userId).id();
        return planRepository.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(userId, semesterId)
                .stream().map(PlanResponse::from).toList();
    }

    // MySQL 기본 격리 수준에서는 잠금 전에 프로필을 읽은 시점의 개수가 보일 수 있다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PlanResponse create(Long userId, PlanCreateRequest request) {
        var semester = semesterService.lockCurrentForPlans(userId);
        Long semesterId = semester.id();
        if (planRepository.countByUserIdAndSemesterId(userId, semesterId) >= MAX_PLANS) {
            throw new BusinessException(ErrorCode.PLAN_LIMIT_EXCEEDED);
        }
        if (planRepository.existsByUserIdAndSemesterIdAndTitle(userId, semesterId, request.title())) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
        }
        if (request.categoryId() != null) throw new BusinessException(ErrorCode.INVALID_INPUT);

        PlanPeriod period = PlanWeekCalculator.resolve(semester.semesterStart(), request.startWeek(),
                request.endWeek(), request.startDate(), request.endDate());
        Plan plan = Plan.create(userId, semesterId, request.title(), request.type(), request.credits(),
                request.loadLevel(), period, request.hoursPerWeek(), request.priority(), request.noExam(),
                request.examOnly(), request.studyDays());
        return PlanResponse.from(planRepository.save(plan));
    }
}
