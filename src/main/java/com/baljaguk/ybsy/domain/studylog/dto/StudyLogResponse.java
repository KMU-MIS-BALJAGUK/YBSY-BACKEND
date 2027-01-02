package com.baljaguk.ybsy.domain.studylog.dto;

import com.baljaguk.ybsy.domain.studylog.entity.StudyLog;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

public record StudyLogResponse(
        @Schema(description = "기록 id") Long id,
        @Schema(description = "공부한 날짜", example = "2026-09-01") LocalDate date,
        @Schema(description = "계획 id. 자격증 기록이면 null", nullable = true) Long planId,
        @Schema(description = "자격증 회차 id. 계획 기록이면 null", nullable = true) Long certificateId,
        @Schema(description = "실제로 한 시간", example = "1.5") BigDecimal hours
) {

    public static StudyLogResponse from(StudyLog log) {
        return new StudyLogResponse(log.getId(), log.getStudyDate(), log.getPlanId(), log.getCertificateId(),
                log.getHours());
    }
}
