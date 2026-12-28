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
        @Schema(description = "접수 시작일 출처: true 자동 채움, false 직접 입력, null 출처 미상", nullable = true) Boolean applyStartInferred,
        @Schema(description = "접수 종료일 출처: true 자동 채움, false 직접 입력, null 출처 미상", nullable = true) Boolean applyEndInferred,
        @Schema(description = "시험일 또는 시험 기간 시작일. 일정의 확정 여부는 scheduleStatus로 확인") LocalDate examDate,
        @Schema(description = "시험 기간 종료일. null이면 별도 기간 정보 없음", nullable = true) LocalDate examEndDate,
        @Schema(description = "verified: 공식 확인, unverified: 확인 필요, estimated: 예상 일정",
                allowableValues = {"verified", "unverified", "estimated"}) ScheduleStatus scheduleStatus,
        @Schema(description = "공용 회차의 접수 기간 공식 확인 여부. 개인 회차는 false이며 날짜 출처를 별도 확인") boolean registrationVerified,
        int prepWeeks,
        BigDecimal defaultStudyHours,
        @Schema(description = "시행 기관 공고 링크. 출처가 없으면 null", nullable = true) String sourceUrl,
        @Schema(description = "로그인한 사용자가 직접 추가한 회차인지 여부") boolean custom) {

    public static CertificateResponse from(Certificate certificate) {
        return new CertificateResponse(certificate.getId(), certificate.getName(), displayRound(certificate),
                certificate.getApplyStart(), certificate.getApplyEnd(), certificate.getApplyStartInferred(), certificate.getApplyEndInferred(), certificate.getExamDate(),
                certificate.getExamEndDate(),
                certificate.getScheduleStatus(), certificate.isRegistrationVerified(), certificate.getPrepWeeks(), certificate.getDefaultStudyHours(), certificate.getSourceUrl(),
                certificate.isCustom());
    }

    // 기존 선택 ID가 예정명에 연결돼 있어도 사용자에게는 동일한 정식 회차명을 보여준다.
    private static String displayRound(Certificate certificate) {
        if (!certificate.isCustom() && "정보처리기사".equals(certificate.getName())
                && "2027년 정기 1회 필기 (예정)".equals(certificate.getRound())) {
            return "2027년 정기 1회 필기";
        }
        return certificate.getRound();
    }
}
