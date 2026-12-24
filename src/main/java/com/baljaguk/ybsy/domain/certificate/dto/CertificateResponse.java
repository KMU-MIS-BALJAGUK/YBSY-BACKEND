package com.baljaguk.ybsy.domain.certificate.dto;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import com.baljaguk.ybsy.domain.certificate.entity.ScheduleStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CertificateResponse(
        Long id,
        String name,
        String round,
        LocalDate applyStart,
        LocalDate applyEnd,
        @Schema(description = "공식 확인된 단일 시험일. 미확인 공용 회차는 null", nullable = true) LocalDate examDate,
        @Schema(description = "시험 기간 종료일. null이면 별도 기간 정보 없음", nullable = true) LocalDate examEndDate,
        @Schema(description = "VERIFIED: 공식 일정 확인, UNVERIFIED: 확인 전, ESTIMATED: 예상 일정") ScheduleStatus scheduleStatus,
        int prepWeeks,
        BigDecimal defaultStudyHours,
        @Schema(description = "시행 기관 공고 링크. 출처가 없으면 null", nullable = true) String sourceUrl,
        @Schema(description = "로그인한 사용자가 직접 추가한 회차인지 여부") boolean custom) {

    public static CertificateResponse from(Certificate certificate) {
        boolean showDates = certificate.isCustom() || certificate.getScheduleStatus() == ScheduleStatus.VERIFIED;
        return new CertificateResponse(certificate.getId(), certificate.getName(), certificate.getRound(),
                showDates ? certificate.getApplyStart() : null,
                showDates ? certificate.getApplyEnd() : null,
                showDates ? certificate.getExamDate() : null,
                showDates ? certificate.getExamEndDate() : null,
                certificate.getScheduleStatus(), certificate.getPrepWeeks(), certificate.getDefaultStudyHours(), certificate.getSourceUrl(),
                certificate.isCustom());
    }
}
