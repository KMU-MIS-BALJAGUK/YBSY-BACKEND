package com.baljaguk.ybsy.domain.certificate.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import tools.jackson.databind.annotation.JsonDeserialize;

public record UserCertificateCreateRequest(
        @NotNull @Positive @JsonDeserialize(using = CertificateIdDeserializer.class) Long certificateId,
        @Min(1) @Max(16) @JsonDeserialize(using = CertificateIntegerDeserializer.class) Integer prepWeeks,
        @DecimalMin("1") @DecimalMax("40") @Digits(integer = 2, fraction = 2) BigDecimal studyHours) {}
