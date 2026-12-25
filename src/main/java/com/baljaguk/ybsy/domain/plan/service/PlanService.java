package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.dto.PlanCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanBulkCreateRequest;
import com.baljaguk.ybsy.domain.plan.dto.PlanUpdateRequest;
import com.baljaguk.ybsy.domain.plan.entity.ExamOnly;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import tools.jackson.databind.JsonNode;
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
    private final Clock clock;

    public List<PlanResponse> list(Long userId) {
        Long semesterId = semesterService.currentForPlans(userId).id();
        return planRepository.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(userId, semesterId)
                .stream().map(PlanResponse::from).toList();
    }

    // MySQL 기본 격리 수준에서는 잠금 전에 프로필을 읽은 시점의 개수가 보일 수 있다.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PlanResponse create(Long userId, PlanCreateRequest request) {
        return create(userId, request, false);
    }

    private PlanResponse create(Long userId, PlanCreateRequest request, boolean allowMatchingWeeksAndDates) {
        var semester = semesterService.lockCurrentForPlans(userId);
        Long semesterId = semester.id();
        if (planRepository.countByUserIdAndSemesterId(userId, semesterId) >= MAX_PLANS) {
            throw new BusinessException(ErrorCode.PLAN_LIMIT_EXCEEDED);
        }
        if (planRepository.existsByUserIdAndSemesterIdAndTitle(userId, semesterId, request.title())) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
        }
        if (request.categoryId() != null) throw new BusinessException(ErrorCode.INVALID_INPUT);

        PlanPeriod period = allowMatchingWeeksAndDates
                ? resolvePeriod(semester.semesterStart(), request.startWeek(), request.endWeek(), request.startDate(), request.endDate())
                : PlanWeekCalculator.resolve(semester.semesterStart(), request.startWeek(),
                        request.endWeek(), request.startDate(), request.endDate());
        Plan plan = Plan.create(userId, semesterId, request.title(), request.type(), request.credits(),
                request.loadLevel(), period, request.hoursPerWeek(), request.priority(), request.noExam(),
                request.examOnly(), request.studyDays());
        return PlanResponse.from(planRepository.save(plan));
    }
    public PlanResponse get(Long userId, Long id) {
        Long semesterId = semesterService.currentForPlans(userId).id();
        return PlanResponse.from(find(userId, semesterId, id));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<PlanResponse> createBulk(Long userId, PlanBulkCreateRequest request) {
        Long semesterId = semesterService.lockCurrentForPlans(userId).id();
        if (planRepository.countByUserIdAndSemesterId(userId, semesterId) + request.plans().size() > MAX_PLANS) {
            throw new BusinessException(ErrorCode.PLAN_LIMIT_EXCEEDED);
        }
        List<PlanResponse> result = new ArrayList<>();
        for (PlanCreateRequest plan : request.plans()) result.add(create(userId, plan, true));
        return result;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PlanResponse update(Long userId, Long id, PlanUpdateRequest request) {
        var semester = semesterService.lockCurrentForPlans(userId);
        Plan plan = find(userId, semester.id(), id);
        String title = request.title() == null ? plan.getTitle() : request.title().strip();
        if (planRepository.existsByUserIdAndSemesterIdAndTitleAndIdNot(userId, semester.id(), title, id)) {
            throw new BusinessException(ErrorCode.PLAN_TITLE_DUPLICATED);
        }
        PlanType type = request.type() == null ? plan.getType() : request.type();
        Integer credits = request.credits() == null ? (type == PlanType.CLASS ? plan.getCredits() : null) : credits(request.credits());
        boolean noExam = request.noExam() == null ? (type == PlanType.CLASS && plan.isNoExam()) : request.noExam();
        ExamOnly examOnly = request.examOnly() == null ? (type == PlanType.CLASS && !noExam ? plan.getExamOnly() : null) : exam(request.examOnly());
        boolean periodChanged = request.startWeek() != null || request.endWeek() != null || request.startDate() != null || request.endDate() != null;
        PlanPeriod period = periodChanged ? resolvePeriod(semester.semesterStart(), request.startWeek(), request.endWeek(),
                request.startDate(), request.endDate()) : plan.getPeriod();
        plan.revise(title, type, credits, request.loadLevel() == null ? plan.getLoadLevel() : request.loadLevel(), period,
                request.hoursPerWeek() == null ? plan.getHoursPerWeek() : request.hoursPerWeek(),
                request.priority() == null ? plan.getPriority() : request.priority(), noExam, examOnly,
                request.studyDays() == null ? plan.studyDays() : request.studyDayValues());
        return PlanResponse.from(plan);
    }

    private PlanPeriod resolvePeriod(LocalDate semesterStart, Integer startWeek, Integer endWeek,
                                     LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            return PlanWeekCalculator.resolve(semesterStart, startWeek, endWeek, null, null);
        }
        PlanPeriod period = PlanWeekCalculator.resolve(semesterStart, null, null, startDate, endDate);
        boolean hasWeeks = startWeek != null || endWeek != null;
        if (hasWeeks && (!Integer.valueOf(period.startWeek()).equals(startWeek)
                || !Integer.valueOf(period.endWeek()).equals(endWeek))) {
            throw new BusinessException(ErrorCode.PLAN_INVALID_PERIOD);
        }
        return period;
    }

    private Integer credits(JsonNode node) {
        if (node.isNull()) return null;
        if (!node.isIntegralNumber() || !node.canConvertToInt()) throw new BusinessException(ErrorCode.INVALID_INPUT);
        return node.intValue();
    }

    private ExamOnly exam(JsonNode node) {
        if (node.isNull()) return null;
        if (!node.isString()) throw new BusinessException(ErrorCode.INVALID_INPUT);
        try { return ExamOnly.fromJson(node.asString()); }
        catch (IllegalArgumentException e) { throw new BusinessException(ErrorCode.INVALID_INPUT); }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PlanResponse stop(Long userId, Long id) {
        Plan plan = find(userId, semesterService.lockCurrentForPlans(userId).id(), id);
        plan.stop(Instant.now(clock));
        return PlanResponse.from(plan);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PlanResponse restart(Long userId, Long id) {
        Plan plan = find(userId, semesterService.lockCurrentForPlans(userId).id(), id);
        plan.restart();
        return PlanResponse.from(plan);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void delete(Long userId, Long id) {
        Plan plan = find(userId, semesterService.lockCurrentForPlans(userId).id(), id);
        planRepository.delete(plan);
    }

    private Plan find(Long userId, Long semesterId, Long id) {
        return planRepository.findByIdAndUserIdAndSemesterId(id, userId, semesterId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

}
