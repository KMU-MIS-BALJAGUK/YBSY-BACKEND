package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanService {

    private static final long MAX_PLANS_PER_SEMESTER = 30;

    private final PlanRepository planRepository;
    private final PlanContextProvider planContextProvider;

    public PlanService(PlanRepository planRepository, PlanContextProvider planContextProvider) {
        this.planRepository = planRepository;
        this.planContextProvider = planContextProvider;
    }

    @Transactional(readOnly = true)
    public List<PlanResponse> getPlans() {
        PlanContext context = planContextProvider.getCurrentContext();
        return planRepository
                .findAllByUserIdAndSemesterIdOrderByStartWeekAscIdAsc(context.userId(), context.semesterId())
                .stream()
                .map(PlanResponse::from)
                .toList();
    }

    @Transactional
    public PlanResponse createPlan(PlanCreateRequest request) {
        PlanContext context = planContextProvider.getCurrentContextForPlanCreation();
        if (planRepository.countByUserIdAndSemesterId(context.userId(), context.semesterId())
                >= MAX_PLANS_PER_SEMESTER) {
            throw new BusinessException(ErrorCode.PLAN_LIMIT_EXCEEDED);
        }
        if (planRepository.existsByUserIdAndSemesterIdAndTitle(
                context.userId(), context.semesterId(), request.title())) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
        }

        ResolvedPeriod period = resolvePeriod(request, context.semesterStartDate());
        Plan plan = Plan.create(
                context.userId(), context.semesterId(), request.title(), request.type(), request.credits(),
                request.loadLevel(), period.startWeek(), period.endWeek(), period.startDate(), period.endDate(),
                request.hoursPerWeek(), request.priority(), request.categoryId(),
                Boolean.TRUE.equals(request.noExam()), Boolean.TRUE.equals(request.examOnly()), request.studyDays());
        return PlanResponse.from(planRepository.save(plan));
    }

    private ResolvedPeriod resolvePeriod(PlanCreateRequest request, LocalDate semesterStartDate) {
        if (request.startWeek() != null) {
            return new ResolvedPeriod(request.startWeek(), request.endWeek(), null, null);
        }
        if (semesterStartDate == null) {
            throw new BusinessException(ErrorCode.PLAN_SEMESTER_START_REQUIRED);
        }

        int startWeek = toSemesterWeek(semesterStartDate, request.startDate());
        int endWeek = toSemesterWeek(semesterStartDate, request.endDate());
        if (startWeek < 1 || endWeek > 16) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "날짜는 개강일부터 16주 이내여야 합니다.");
        }
        return new ResolvedPeriod(startWeek, endWeek, request.startDate(), request.endDate());
    }

    private int toSemesterWeek(LocalDate semesterStartDate, LocalDate date) {
        if (date.isBefore(semesterStartDate)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "날짜는 개강일 이후여야 합니다.");
        }
        return (int) (ChronoUnit.DAYS.between(semesterStartDate, date) / 7) + 1;
    }

    private record ResolvedPeriod(int startWeek, int endWeek, LocalDate startDate, LocalDate endDate) {
    }
}
