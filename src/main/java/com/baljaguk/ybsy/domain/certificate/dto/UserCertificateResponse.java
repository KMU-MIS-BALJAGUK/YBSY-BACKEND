package com.baljaguk.ybsy.domain.certificate.dto;

import com.baljaguk.ybsy.domain.certificate.entity.UserCertificate;
import java.math.BigDecimal;

public record UserCertificateResponse(Long certificateId, int prepWeeks, BigDecimal studyHours,
                                      CertificateResponse certificate) {
    public static UserCertificateResponse from(UserCertificate selection) {
        return new UserCertificateResponse(selection.getCertificateId(), selection.getPrepWeeks(),
                selection.getStudyHours(), CertificateResponse.from(selection.getCertificate()));
    }
}
