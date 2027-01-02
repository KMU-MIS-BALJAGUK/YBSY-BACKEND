package com.baljaguk.ybsy.domain.studylog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;

/** PUT /logs. planId 와 certificateId 중 하나만 보낸다. */
public record StudyLogSaveRequest(
        @Schema(description = "공부한 날짜", example = "2026-09-01")
        @NotNull(message = "날짜를 고르세요.")
        LocalDate date,

        @Schema(description = "계획 id. certificateId 와 함께 보낼 수 없다", example = "1", nullable = true)
        Long planId,

        @Schema(description = "자격증 회차 id. planId 와 함께 보낼 수 없다", nullable = true)
        Long certificateId,

        @Schema(description = "실제로 한 시간 (0~24, 소수 둘째 자리까지). 0은 그날 하지 않았다는 기록", example = "1.5")
        @NotNull(message = "공부한 시간을 입력하세요.")
        @DecimalMin(value = "0", message = "시간은 0~24시간 사이로 넣어 주세요.")
        @DecimalMax(value = "24", message = "시간은 0~24시간 사이로 넣어 주세요.")
        @Digits(integer = 2, fraction = 2, message = "시간은 소수 둘째 자리까지 넣어 주세요.")
        BigDecimal hours
) {

    /** 원본 CHECK study_logs_one_target. */
    @Schema(hidden = true)
    @AssertTrue(message = "계획과 자격증 중 하나만 고르세요.")
    public boolean isExactlyOneTarget() {
        return (planId == null) != (certificateId == null);
    }
}
