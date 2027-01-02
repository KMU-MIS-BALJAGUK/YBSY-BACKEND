package com.baljaguk.ybsy.domain.plan.dto;

import com.baljaguk.ybsy.domain.plan.entity.ExamOnly;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import io.swagger.v3.oas.annotations.media.Schema;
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
import tools.jackson.databind.annotation.JsonDeserialize;

public record PlanCreateRequest(
        @NotBlank @Size(max = 30) String title,
        @NotNull PlanType type,
        @JsonDeserialize(using = PlanIntegerDeserializer.class)
        @Min(1) @Max(12) Integer credits,
        PlanLoadLevel loadLevel,
        @JsonDeserialize(using = PlanIntegerDeserializer.class)
        @Min(1) @Max(16) Integer startWeek,
        @JsonDeserialize(using = PlanIntegerDeserializer.class)
        @Min(1) @Max(16) Integer endWeek,
        LocalDate startDate,
        LocalDate endDate,
        @NotNull @DecimalMin("0.5") @DecimalMax("60") BigDecimal hoursPerWeek,
        @NotNull PlanPriority priority,
        @Schema(description = "내 유형 id. type 이 custom 일 때만. 없으면 \"기타\"") Long categoryId,
        Boolean noExam,
        ExamOnly examOnly,
        @JsonDeserialize(contentUsing = PlanIntegerDeserializer.class)
        @Size(max = 7) List<@NotNull @Min(0) @Max(6) Integer> studyDays) {

    public PlanCreateRequest {
        if (title != null) title = title.strip();
        noExam = Boolean.TRUE.equals(noExam);
        if (loadLevel == null) loadLevel = PlanLoadLevel.NORMAL;
        if (studyDays == null) studyDays = List.of();
    }

    @Schema(hidden = true)
    @AssertTrue(message = "내 유형은 type이 custom일 때만 지정할 수 있습니다.")
    public boolean isCategoryOnlyForCustom() {
        return categoryId == null || type == null || type == PlanType.CUSTOM;
    }

    @AssertTrue(message = "주당 시간은 0.5시간 단위로 입력하세요.")
    public boolean isHoursStepValid() {
        return hoursPerWeek == null || Plan.isHalfHourIncrement(hoursPerWeek);
    }
}
