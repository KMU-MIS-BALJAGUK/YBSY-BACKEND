package com.baljaguk.ybsy.domain.certificate.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "user_certificates")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserCertificate extends BaseTimeEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "user_id", nullable = false) private Long userId;
    @Column(name = "certificate_id", nullable = false) private Long certificateId;
    @Column(name = "semester_id", nullable = false) private Long semesterId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "certificate_id", insertable = false, updatable = false)
    private Certificate certificate;
    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal studyHours;
    @Column(nullable = false)
    private int prepWeeks;

    public static UserCertificate create(Long userId, Long semesterId, Certificate certificate,
                                         int prepWeeks, BigDecimal studyHours) {
        UserCertificate selection = new UserCertificate();
        selection.userId = userId;
        selection.semesterId = semesterId;
        selection.certificateId = certificate.getId();
        selection.certificate = certificate;
        selection.change(prepWeeks, studyHours);
        return selection;
    }

    public void change(int weeks, BigDecimal hours) {
        if (weeks < 1 || weeks > 16 || hours == null || hours.compareTo(BigDecimal.ONE) < 0
                || hours.compareTo(BigDecimal.valueOf(40)) > 0 || hours.stripTrailingZeros().scale() > 2) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        this.prepWeeks = weeks;
        this.studyHours = hours;
    }
}
