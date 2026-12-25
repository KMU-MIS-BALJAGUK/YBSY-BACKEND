package com.baljaguk.ybsy.domain.plan.service;

import com.baljaguk.ybsy.domain.plan.entity.PlanPeriod;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

public final class PlanWeekCalculator {
    private PlanWeekCalculator() {}

    public static PlanPeriod resolve(LocalDate semesterStart, Integer first, Integer last,
                                     LocalDate start, LocalDate end) {
        if (first != null && last != null && start == null && end == null) {
            return new PlanPeriod(first, last, null, null);
        }
        PlanPeriod period = intersect(semesterStart, start, end)
                .orElseThrow(() -> new BusinessException(ErrorCode.PLAN_INVALID_PERIOD));
        if ((first != null || last != null)
                && (!Integer.valueOf(period.startWeek()).equals(first) || !Integer.valueOf(period.endWeek()).equals(last))) {
            throw new BusinessException(ErrorCode.PLAN_INVALID_PERIOD);
        }
        return period;
    }

    /** 날짜가 학기와 겹치지 않으면 비우고, 겹치는 경우 날짜는 보존하면서 주차만 제한한다. */
    public static Optional<PlanPeriod> intersect(LocalDate semesterStart, LocalDate start, LocalDate end) {
        if (semesterStart == null || start == null || end == null || start.isAfter(end)) {
            throw new BusinessException(ErrorCode.PLAN_INVALID_PERIOD);
        }
        long first = Math.floorDiv(ChronoUnit.DAYS.between(semesterStart, start), 7) + 1;
        long last = Math.floorDiv(ChronoUnit.DAYS.between(semesterStart, end), 7) + 1;
        if (last < 1 || first > 16) return Optional.empty();
        return Optional.of(new PlanPeriod((int) Math.max(1, first), (int) Math.min(16, last), start, end));
    }
}
