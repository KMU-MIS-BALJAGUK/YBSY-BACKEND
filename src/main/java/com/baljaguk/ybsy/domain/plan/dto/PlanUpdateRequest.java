package com.baljaguk.ybsy.domain.plan.dto;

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
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.annotation.JsonDeserialize;

/** PATCH: 생략은 유지. credits·examOnly·studyDays·categoryId는 명시적 null로 지울 수 있다. */
public record PlanUpdateRequest(
        @Size(max = 30) String title,
        PlanType type,
        @Schema(implementation = Integer.class, format = "int32", minimum = "1", maximum = "12", nullable = true, description = "수업 학점. 생략은 유지, null은 해제") JsonNode credits,
        PlanLoadLevel loadLevel,
        @Min(1) @Max(16) @JsonDeserialize(using = PlanIntegerDeserializer.class) Integer startWeek,
        @Min(1) @Max(16) @JsonDeserialize(using = PlanIntegerDeserializer.class) Integer endWeek,
        LocalDate startDate,
        LocalDate endDate,
        @DecimalMin("0.5") @DecimalMax("60") BigDecimal hoursPerWeek,
        PlanPriority priority,
        @Schema(implementation = Long.class, nullable = true, description = "내 유형 id. type이 custom일 때만. 생략은 유지, null은 기타") JsonNode categoryId,
        Boolean noExam,
        @Schema(type = "string", allowableValues = {"midterm", "final"}, nullable = true, description = "한 시험만 응시. 생략은 유지, null은 해제") JsonNode examOnly,
        @Schema(implementation = Integer[].class, description = "월=0~일=6. 생략하면 유지하고 null 또는 빈 배열은 전체 해제합니다.", nullable = true)
        JsonNode studyDays) {
    @Schema(hidden = true)
    @AssertTrue(message = "주당 시간은 0.5시간 단위로 입력하세요.")
    public boolean isHoursStepValid() {
        return hoursPerWeek == null || Plan.isHalfHourIncrement(hoursPerWeek);
    }

    @Schema(hidden = true)
    @AssertTrue(message = "요일은 중복 없이 0~6의 정수로 최대 7개까지 입력하세요.")
    public boolean isStudyDaysValid() {
        if (studyDays == null || studyDays.isNull()) return true;
        if (!studyDays.isArray() || studyDays.size() > 7) return false;
        int mask = 0;
        for (JsonNode day : studyDays) {
            if (!day.isIntegralNumber() || !day.canConvertToInt()) return false;
            int value = day.intValue();
            if (value < 0 || value > 6 || (mask & (1 << value)) != 0) return false;
            mask |= 1 << value;
        }
        return true;
    }

    /** @Valid 검증을 통과한 명시적 null 또는 배열을 요일 목록으로 바꾼다. */
    public List<Integer> studyDayValues() {
        if (studyDays == null || studyDays.isNull()) return List.of();
        List<Integer> values = new ArrayList<>();
        for (JsonNode day : studyDays) values.add(day.intValue());
        return values;
    }
}
