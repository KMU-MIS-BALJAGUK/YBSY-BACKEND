package com.baljaguk.ybsy.domain.certificate;

import com.baljaguk.ybsy.domain.certificate.entity.Certificate;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class CertificateFixture {
    private CertificateFixture() {}

    public static Certificate round(String name, String round, LocalDate examDate, Long ownerId) {
        return Certificate.of(name, round, examDate.minusDays(14), examDate.minusDays(7),
                examDate, 6, BigDecimal.valueOf(8), null, ownerId);
    }
}
