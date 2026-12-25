package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanPeriod;
import com.baljaguk.ybsy.domain.plan.repository.PlanRepository;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 학기 설정 저장 트랜잭션 안에서 현재 학기의 날짜 기반 계획만 갱신한다. */
@Service
@RequiredArgsConstructor
public class PlanWeekRecalculationService {
    private final PlanRepository plans;

    public record Result(int recalculatedPlanCount, int outsidePlanCount) {
        public static Result unchanged() { return new Result(0, 0); }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Result recalculate(Long userId, Long semesterId, LocalDate semesterStart) {
        int changed = 0;
        int outside = 0;
        for (Plan plan : plans.findAllByUserIdAndSemesterIdOrderByTypeAscPeriodStartWeekAscIdAsc(userId, semesterId)) {
            PlanPeriod period = plan.getPeriod();
            if (period.startDate() == null) continue;
            long first = Math.floorDiv(ChronoUnit.DAYS.between(semesterStart, period.startDate()), 7) + 1;
            long last = Math.floorDiv(ChronoUnit.DAYS.between(semesterStart, period.endDate()), 7) + 1;
            if (last < 1 || first > 16) {
                outside++;
                continue;
            }
            int from = (int) Math.max(1, first);
            int to = (int) Math.min(16, last);
            if (period.startWeek() != from || period.endWeek() != to) {
                plan.recalculateWeeks(from, to);
                changed++;
            }
        }
        return new Result(changed, outside);
    }
}
