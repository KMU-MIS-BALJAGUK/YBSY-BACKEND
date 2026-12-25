package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.entity.PlanPeriod;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public final class PlanWeekCalculator {
    private PlanWeekCalculator() {}

    public static PlanPeriod resolve(LocalDate semesterStart, Integer first, Integer last,
                                     LocalDate start, LocalDate end) {
        if (first != null && last != null && start == null && end == null) {
            return new PlanPeriod(first, last, null, null);
        }
        if (first != null || last != null || start == null || end == null || semesterStart == null) {
            throw new BusinessException(ErrorCode.PLAN_INVALID_PERIOD);
        }
        return new PlanPeriod(week(semesterStart, start), week(semesterStart, end), start, end);
    }

    private static int week(LocalDate semesterStart, LocalDate date) {
        long days = ChronoUnit.DAYS.between(semesterStart, date);
        if (days < 0 || days >= 16 * 7) throw new BusinessException(ErrorCode.PLAN_INVALID_PERIOD);
        return (int) (days / 7) + 1;
    }
}
