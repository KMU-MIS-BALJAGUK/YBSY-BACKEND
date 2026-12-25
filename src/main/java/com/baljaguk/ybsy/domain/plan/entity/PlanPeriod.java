package com.baljaguk.ybsy.domain.plan.entity;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

@Embeddable
public record PlanPeriod(int startWeek, int endWeek, LocalDate startDate, LocalDate endDate) {
    public PlanPeriod {
        if (startWeek < 1 || startWeek > endWeek || endWeek > 16
                || (startDate == null) != (endDate == null)
                || (startDate != null && startDate.isAfter(endDate))) {
            throw new BusinessException(ErrorCode.PLAN_INVALID_PERIOD);
        }
    }
}
