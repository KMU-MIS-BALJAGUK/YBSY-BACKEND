package com.baljaguk.ybsy.domain.certificate.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "certificates")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Certificate extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 100)
    private String round;

    @Column(nullable = false)
    private LocalDate applyStart;

    @Column(nullable = false)
    private LocalDate applyEnd;

    @Column(nullable = false)
    private LocalDate examDate;

    /** null은 기존 데이터의 출처 미상이다. */
    private Boolean applyStartInferred;
    private Boolean applyEndInferred;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ScheduleStatus scheduleStatus = ScheduleStatus.UNVERIFIED;

    /** 공용 회차 접수 기간이 공식 공고와 대조됐는지. */
    @Column(nullable = false)
    private boolean registrationVerified;

    /** 시험 기간 종료일. null이면 별도 기간 정보가 없다. */
    private LocalDate examEndDate;

    @Column(nullable = false)
    private int prepWeeks;

    @Column(nullable = false, precision = 4, scale = 1)
    private BigDecimal defaultStudyHours;

    @Column(length = 2048)
    private String sourceUrl;

    /** 공용 회차는 null, 직접 추가한 회차는 등록한 사용자 ID. */
    private Long ownerId;

    public static Certificate of(String name, String round, LocalDate applyStart, LocalDate applyEnd,
                                 LocalDate examDate, int prepWeeks, BigDecimal defaultStudyHours,
                                 String sourceUrl, Long ownerId) {
        if (name == null || name.isBlank() || name.length() > 100
                || round == null || round.isBlank() || round.length() > 100) {
            throw new IllegalArgumentException("자격증 이름과 회차는 각각 1~100자여야 합니다.");
        }
        if (applyStart == null || applyEnd == null || examDate == null
                || applyStart.isAfter(applyEnd) || !applyEnd.isBefore(examDate)) {
            throw new IllegalArgumentException("접수 시작일은 마감일 이전 또는 당일이고 마감일은 시험일 전이어야 합니다.");
        }
        if (prepWeeks < 1 || prepWeeks > 16 || defaultStudyHours == null
                || defaultStudyHours.compareTo(BigDecimal.ONE) < 0
                || defaultStudyHours.compareTo(BigDecimal.valueOf(40)) > 0
                || defaultStudyHours.stripTrailingZeros().scale() > 1) {
            throw new IllegalArgumentException("준비 기간은 1~16주, 기본 주당 학습 시간은 1~40시간(소수 첫째 자리까지)입니다.");
        }
        if (sourceUrl != null && sourceUrl.length() > 2048) {
            throw new IllegalArgumentException("출처 링크는 최대 2048자입니다.");
        }

        Certificate certificate = new Certificate();
        certificate.name = name.strip();
        certificate.round = round.strip();
        certificate.applyStart = applyStart;
        certificate.applyEnd = applyEnd;
        certificate.examDate = examDate;
        certificate.prepWeeks = prepWeeks;
        certificate.defaultStudyHours = defaultStudyHours;
        certificate.sourceUrl = sourceUrl;
        certificate.ownerId = ownerId;
        return certificate;
    }

    public static Certificate custom(String name, String round, LocalDate applyStart, LocalDate applyEnd,
                                     LocalDate examDate, int prepWeeks, BigDecimal hours, String sourceUrl,
                                     Long ownerId, boolean startInferred, boolean endInferred) {
        if (ownerId == null) throw new IllegalArgumentException("직접 추가 회차의 소유자가 필요합니다.");
        Certificate certificate = of(name, round, applyStart, applyEnd, examDate, prepWeeks, hours, sourceUrl, ownerId);
        certificate.applyStartInferred = startInferred;
        certificate.applyEndInferred = endInferred;
        return certificate;
    }

    /** VERIFIED 공용 회차는 기존 계약상 접수 기간과 단일 시험일이 모두 공식 확인된 상태다. */
    public boolean isRegistrationVerified() {
        return !isCustom() && (registrationVerified || scheduleStatus == ScheduleStatus.VERIFIED);
    }

    public boolean isCustom() {
        return ownerId != null;
    }
}
