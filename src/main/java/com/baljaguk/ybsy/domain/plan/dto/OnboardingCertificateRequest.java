package com.baljaguk.ybsy.domain.plan.dto;

import com.baljaguk.ybsy.domain.certificate.dto.CertificateIdDeserializer;
import com.baljaguk.ybsy.domain.certificate.dto.CertificateIntegerDeserializer;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;
import tools.jackson.databind.annotation.JsonDeserialize;

public record OnboardingCertificateRequest(
        @Positive @JsonDeserialize(using = CertificateIdDeserializer.class) Long certificateId,
        String name,
        LocalDate examDate,
        @NotNull @Min(1) @Max(16) @JsonDeserialize(using = CertificateIntegerDeserializer.class) Integer prepWeeks,
        @NotNull @DecimalMin("1") @DecimalMax("40") @Digits(integer = 2, fraction = 2) BigDecimal studyHours) {

    public OnboardingCertificateRequest {
        if (name != null) {
            name = name.strip();
            if (name.codePointCount(0, name.length()) > 30) name = name.substring(0, name.offsetByCodePoints(0, 30));
        }
    }

    @AssertTrue(message = "회차 ID 또는 자격증 이름과 시험일이 필요합니다.")
    public boolean isCertificateSpecified() {
        return certificateId != null || (name != null && !name.isBlank() && examDate != null);
    }

    @AssertTrue(message = "직접 추가 자격증의 학습 시간은 소수 첫째 자리까지 입력하세요.")
    public boolean isCustomHoursValid() {
        return certificateId != null || studyHours == null || studyHours.stripTrailingZeros().scale() <= 1;
    }
}
