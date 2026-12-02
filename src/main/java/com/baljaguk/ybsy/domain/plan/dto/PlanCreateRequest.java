package com.baljaguk.ybsy.domain.plan.dto;

import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PlanCreateRequest(
        @NotBlank @Size(min = 1, max = 30) String title,
        @NotNull PlanType type,
        @Min(1) @Max(12) Integer credits,
        @NotNull PlanLoadLevel loadLevel,
        @Min(1) @Max(16) Integer startWeek,
        @Min(1) @Max(16) Integer endWeek,
        LocalDate startDate,
        LocalDate endDate,
        @NotNull @DecimalMin("0.5") @DecimalMax("60.0") BigDecimal hoursPerWeek,
        @NotNull PlanPriority priority,
        Long categoryId,
        Boolean noExam,
        Boolean examOnly,
        @Size(max = 7) List<@Min(1) @Max(7) Integer> studyDays) {

    @AssertTrue(message = "주차 또는 날짜 기간을 하나 지정해야 하며 시작은 끝보다 늦을 수 없습니다.")
    public boolean isPeriodValid() {
        boolean weeksProvided = startWeek != null && endWeek != null;
        boolean datesProvided = startDate != null && endDate != null;
        if (weeksProvided == datesProvided || (startWeek == null) != (endWeek == null)
                || (startDate == null) != (endDate == null)) {
            return false;
        }
        return weeksProvided ? startWeek <= endWeek : !startDate.isAfter(endDate);
    }

    @AssertTrue(message = "주당 시간은 0.5 단위여야 합니다.")
    public boolean isHoursPerWeekStepValid() {
        return hoursPerWeek == null
                || hoursPerWeek.multiply(BigDecimal.valueOf(2)).stripTrailingZeros().scale() <= 0;
    }

    @AssertTrue(message = "학점과 시험 옵션은 수업 계획에만 설정할 수 있습니다.")
    public boolean isClassOptionsValid() {
        if (type == PlanType.CLASS) {
            return credits != null && credits >= 1 && credits <= 12;
        }
        return credits == null && !Boolean.TRUE.equals(noExam) && !Boolean.TRUE.equals(examOnly);
    }

    @AssertTrue(message = "주로 공부하는 요일에는 중복이 없어야 합니다.")
    public boolean isStudyDaysUnique() {
        return studyDays == null || studyDays.stream().distinct().count() == studyDays.size();
    }
}
