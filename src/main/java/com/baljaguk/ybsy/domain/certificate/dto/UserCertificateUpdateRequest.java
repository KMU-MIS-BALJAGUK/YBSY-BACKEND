package com.baljaguk.ybsy.domain.certificate.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import tools.jackson.databind.annotation.JsonDeserialize;

public record UserCertificateUpdateRequest(
        @Min(1) @Max(16) @JsonDeserialize(using = CertificateIntegerDeserializer.class) Integer prepWeeks,
        @DecimalMin("1") @DecimalMax("40") @Digits(integer = 2, fraction = 2) BigDecimal studyHours) {
    @AssertTrue(message = "수정할 준비 기간 또는 학습 시간이 필요합니다.")
    public boolean isNotEmpty() { return prepWeeks != null || studyHours != null; }
}
