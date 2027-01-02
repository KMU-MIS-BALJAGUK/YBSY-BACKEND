package com.baljaguk.ybsy.domain.studylog.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 실제로 공부한 시간. 계획 또는 자격증 하나의 하루치 (원본 study_logs). */
@Entity
@Table(name = "study_logs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StudyLog extends BaseTimeEntity {

    private static final BigDecimal MAX_HOURS = BigDecimal.valueOf(24);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long userId;

    @Column(nullable = false)
    private Long semesterId;

    /** planId 와 certificateId 중 정확히 하나만 값이 있다. */
    private Long planId;

    private Long certificateId;

    @Column(nullable = false)
    private LocalDate studyDate;

    @Column(nullable = false, precision = 4, scale = 2)
    private BigDecimal hours;

    public static StudyLog create(Long userId, Long semesterId, Long planId, Long certificateId,
                                  LocalDate studyDate, BigDecimal hours) {
        if ((planId == null) == (certificateId == null)) {
            throw new IllegalArgumentException("계획과 자격증 중 하나에만 기록할 수 있습니다.");
        }
        StudyLog log = new StudyLog();
        log.userId = userId;
        log.semesterId = semesterId;
        log.planId = planId;
        log.certificateId = certificateId;
        log.studyDate = Objects.requireNonNull(studyDate);
        log.changeHours(hours);
        return log;
    }

    /** 0 도 기록이다: "그날 하지 않음"을 남기는 것으로, 기록을 지우는 것(계획대로)과 다르다. */
    public void changeHours(BigDecimal hours) {
        if (hours == null || hours.signum() < 0 || hours.compareTo(MAX_HOURS) > 0
                || hours.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("공부 시간은 0~24시간, 소수 둘째 자리까지입니다.");
        }
        this.hours = hours;
    }
}
