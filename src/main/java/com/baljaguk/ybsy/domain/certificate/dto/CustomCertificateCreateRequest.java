package com.baljaguk.ybsy.domain.certificate.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import tools.jackson.databind.annotation.JsonDeserialize;

public record CustomCertificateCreateRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 100) String round,
        LocalDate applyStart,
        LocalDate applyEnd,
        @NotNull LocalDate examDate,
        @NotNull @Min(1) @Max(16) @JsonDeserialize(using = CertificateIntegerDeserializer.class) Integer prepWeeks,
        @NotNull @DecimalMin("1") @DecimalMax("40") @Digits(integer = 2, fraction = 1) BigDecimal studyHours,
        @Size(max = 2048) String sourceUrl) {}
