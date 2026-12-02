package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.dto.PlanBulkCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanResponse;
import com.baljaguk.ybsy.domain.plan.dto.PlanUpdateRequest;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlanService {

    private static final long MAX_PLANS_PER_SEMESTER = 30;

    private final PlanRepository planRepository;
    private final PlanContextProvider planContextProvider;
    private final PlanStudyLogCleaner planStudyLogCleaner;

    public PlanService(
            PlanRepository planRepository,
            PlanContextProvider planContextProvider,
            PlanStudyLogCleaner planStudyLogCleaner) {
        this.planRepository = planRepository;
        this.planContextProvider = planContextProvider;
        this.planStudyLogCleaner = planStudyLogCleaner;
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

    @Transactional(readOnly = true)
    public PlanResponse getPlan(long planId) {
        PlanContext context = planContextProvider.getCurrentContext();
        return PlanResponse.from(findPlan(planId, context));
    }

    @Transactional
    public PlanResponse createPlan(PlanCreateRequest request) {
        PlanContext context = planContextProvider.getCurrentContextForPlanCreation();
        ensureCapacity(context, 1);
        ensureNoDuplicateTitles(List.of(request.title()));
        if (planRepository.existsByUserIdAndSemesterIdAndTitle(
                context.userId(), context.semesterId(), request.title())) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
        }
        return PlanResponse.from(planRepository.save(createEntity(request, context)));
    }

    @Transactional
    public PlanResponse updatePlan(long planId, PlanUpdateRequest request) {
        PlanContext context = planContextProvider.getCurrentContext();
        Plan plan = findPlan(planId, context);

        String title = request.title() == null ? plan.getTitle() : request.title();
        if (!title.equals(plan.getTitle()) && planRepository.existsByUserIdAndSemesterIdAndTitleAndIdNot(
                context.userId(), context.semesterId(), title, planId)) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
        }

        PlanType type = request.type() == null ? plan.getType() : request.type();
        Integer credits = resolveCredits(request, plan, type);
        boolean noExam = resolveExamOption(request.noExam(), plan.isNoExam(), plan.getType(), type);
        boolean examOnly = resolveExamOption(request.examOnly(), plan.isExamOnly(), plan.getType(), type);
        ResolvedPeriod period = resolveUpdatedPeriod(request, plan, context.semesterStartDate());
        Long categoryId = Boolean.TRUE.equals(request.clearCategory())
                ? null
                : request.categoryId() == null ? plan.getCategoryId() : request.categoryId();
        List<Integer> studyDays = request.studyDays() == null ? plan.getStudyDays() : request.studyDays();

        plan.update(
                title, type, credits,
                request.loadLevel() == null ? plan.getLoadLevel() : request.loadLevel(),
                period.startWeek(), period.endWeek(), period.startDate(), period.endDate(),
                request.hoursPerWeek() == null ? plan.getHoursPerWeek() : request.hoursPerWeek(),
                request.priority() == null ? plan.getPriority() : request.priority(),
                categoryId, noExam, examOnly, studyDays);
        return PlanResponse.from(plan);
    }

    @Transactional
    public PlanResponse stopPlan(long planId) {
        PlanContext context = planContextProvider.getCurrentContext();
        Plan plan = findPlan(planId, context);
        if (plan.getStoppedAt() == null) {
            plan.stop(Instant.now());
        }
        return PlanResponse.from(plan);
    }

    @Transactional
    public PlanResponse restartPlan(long planId) {
        PlanContext context = planContextProvider.getCurrentContext();
        Plan plan = findPlan(planId, context);
        plan.restart();
        return PlanResponse.from(plan);
    }

    @Transactional
    public void deletePlan(long planId) {
        PlanContext context = planContextProvider.getCurrentContext();
        Plan plan = findPlan(planId, context);
        planStudyLogCleaner.deleteByPlanIdAndUserIdAndSemesterId(
                planId, context.userId(), context.semesterId());
        planRepository.delete(plan);
    }

    @Transactional
    public List<PlanResponse> createPlans(PlanBulkCreateRequest request) {
        PlanContext context = planContextProvider.getCurrentContextForPlanCreation();
        List<PlanCreateRequest> plans = request.plans();
        ensureCapacity(context, plans.size());
        ensureNoDuplicateTitles(plans.stream().map(PlanCreateRequest::title).toList());

        List<Plan> entities = new ArrayList<>(plans.size());
        for (PlanCreateRequest planRequest : plans) {
            if (planRepository.existsByUserIdAndSemesterIdAndTitle(
                    context.userId(), context.semesterId(), planRequest.title())) {
                throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
            }
            entities.add(createEntity(planRequest, context));
        }
        return planRepository.saveAll(entities).stream().map(PlanResponse::from).toList();
    }

    private Plan findPlan(long planId, PlanContext context) {
        return planRepository.findByIdAndUserIdAndSemesterId(planId, context.userId(), context.semesterId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    private void ensureCapacity(PlanContext context, int requestedCount) {
        if (planRepository.countByUserIdAndSemesterId(context.userId(), context.semesterId()) + requestedCount
                > MAX_PLANS_PER_SEMESTER) {
            throw new BusinessException(ErrorCode.PLAN_LIMIT_EXCEEDED);
        }
    }

    private void ensureNoDuplicateTitles(List<String> titles) {
        Set<String> uniqueTitles = new HashSet<>(titles);
        if (uniqueTitles.size() != titles.size()) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
        }
    }

    private Plan createEntity(PlanCreateRequest request, PlanContext context) {
        ResolvedPeriod period = resolvePeriod(request.startWeek(), request.endWeek(),
                request.startDate(), request.endDate(), context.semesterStartDate());
        return Plan.create(
                context.userId(), context.semesterId(), request.title(), request.type(), request.credits(),
                request.loadLevel(), period.startWeek(), period.endWeek(), period.startDate(), period.endDate(),
                request.hoursPerWeek(), request.priority(), request.categoryId(),
                Boolean.TRUE.equals(request.noExam()), Boolean.TRUE.equals(request.examOnly()), request.studyDays());
    }

    private Integer resolveCredits(PlanUpdateRequest request, Plan plan, PlanType type) {
        if (type != PlanType.CLASS) {
            if (request.credits() != null) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }
            return null;
        }
        if (request.credits() != null) {
            return request.credits();
        }
        return plan.getType() == PlanType.CLASS ? plan.getCredits() : null;
    }

    private boolean resolveExamOption(Boolean requested, boolean current, PlanType currentType, PlanType updatedType) {
        if (updatedType != PlanType.CLASS) {
            if (Boolean.TRUE.equals(requested)) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }
            return false;
        }
        return requested == null ? currentType == PlanType.CLASS && current : requested;
    }

    private ResolvedPeriod resolveUpdatedPeriod(
            PlanUpdateRequest request, Plan plan, LocalDate semesterStartDate) {
        boolean hasRequestedPeriod = request.startWeek() != null || request.endWeek() != null
                || request.startDate() != null || request.endDate() != null;
        if (!hasRequestedPeriod) {
            return new ResolvedPeriod(plan.getStartWeek(), plan.getEndWeek(), plan.getStartDate(), plan.getEndDate());
        }
        return resolvePeriod(request.startWeek(), request.endWeek(),
                request.startDate(), request.endDate(), semesterStartDate);
    }

    private ResolvedPeriod resolvePeriod(
            Integer startWeek, Integer endWeek, LocalDate startDate, LocalDate endDate, LocalDate semesterStartDate) {
        if (startWeek != null) {
            return new ResolvedPeriod(startWeek, endWeek, null, null);
        }
        if (semesterStartDate == null) {
            throw new BusinessException(ErrorCode.PLAN_SEMESTER_START_REQUIRED);
        }

        int calculatedStartWeek = toSemesterWeek(semesterStartDate, startDate);
        int calculatedEndWeek = toSemesterWeek(semesterStartDate, endDate);
        if (calculatedStartWeek < 1 || calculatedEndWeek > 16) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "날짜는 개강일부터 16주 이내여야 합니다.");
        }
        return new ResolvedPeriod(calculatedStartWeek, calculatedEndWeek, startDate, endDate);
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
