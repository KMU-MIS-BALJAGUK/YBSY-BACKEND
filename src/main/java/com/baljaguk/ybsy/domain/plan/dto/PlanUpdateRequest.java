package com.baljaguk.ybsy.domain.plan.dto;

import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PlanUpdateRequest(
        @Size(min = 1, max = 30) String title,
        PlanType type,
        @Min(1) @Max(12) Integer credits,
        PlanLoadLevel loadLevel,
        @Min(1) @Max(16) Integer startWeek,
        @Min(1) @Max(16) Integer endWeek,
        LocalDate startDate,
        LocalDate endDate,
        @DecimalMin("0.5") @DecimalMax("60.0") BigDecimal hoursPerWeek,
        PlanPriority priority,
        Long categoryId,
        Boolean clearCategory,
        Boolean noExam,
        Boolean examOnly,
        @Size(max = 7) List<@Min(1) @Max(7) Integer> studyDays) {

    @AssertTrue(message = "계획 수정 요청에는 수정할 항목을 하나 이상 지정해야 합니다.")
    public boolean isNotEmptyUpdate() {
        return title != null || type != null || credits != null || loadLevel != null
                || startWeek != null || endWeek != null || startDate != null || endDate != null
                || hoursPerWeek != null || priority != null || categoryId != null
                || Boolean.TRUE.equals(clearCategory) || noExam != null || examOnly != null
                || studyDays != null;
    }

    @AssertTrue(message = "계획 제목은 공백만 입력할 수 없습니다.")
    public boolean isTitleValid() {
        return title == null || !title.isBlank();
    }

    @AssertTrue(message = "주차 또는 날짜 기간은 시작과 끝을 함께 지정해야 합니다.")
    public boolean isPeriodValid() {
        boolean anyWeek = startWeek != null || endWeek != null;
        boolean anyDate = startDate != null || endDate != null;
        if (!anyWeek && !anyDate) {
            return true;
        }
        if (anyWeek == anyDate) {
            return false;
        }
        if (anyWeek) {
            return startWeek != null && endWeek != null && startWeek <= endWeek;
        }
        return startDate != null && endDate != null && !startDate.isAfter(endDate);
    }

    @AssertTrue(message = "주당 시간은 0.5 단위여야 합니다.")
    public boolean isHoursPerWeekStepValid() {
        return hoursPerWeek == null
                || hoursPerWeek.multiply(BigDecimal.valueOf(2)).stripTrailingZeros().scale() <= 0;
    }

    @AssertTrue(message = "학점과 시험 옵션은 수업 계획에만 설정할 수 있습니다.")
    public boolean isClassOptionsValid() {
        return type == null || type == PlanType.CLASS
                || (credits == null && !Boolean.TRUE.equals(noExam) && !Boolean.TRUE.equals(examOnly));
    }

    @AssertTrue(message = "카테고리 지정과 카테고리 해제를 함께 요청할 수 없습니다.")
    public boolean isCategoryUpdateValid() {
        return !Boolean.TRUE.equals(clearCategory) || categoryId == null;
    }

    @AssertTrue(message = "주로 공부하는 요일에는 중복이 없어야 합니다.")
    public boolean isStudyDaysUnique() {
        return studyDays == null || studyDays.stream().distinct().count() == studyDays.size();
    }
}
