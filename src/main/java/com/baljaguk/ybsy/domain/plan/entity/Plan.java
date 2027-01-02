package com.baljaguk.ybsy.domain.plan.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "plans")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Plan extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long userId;
    private Long semesterId;
    private String title;
    @Enumerated(EnumType.STRING)
    private PlanType type;
    private Integer credits;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PlanLoadLevel loadLevel;
    @Embedded
    private PlanPeriod period;
    @Column(precision = 3, scale = 1)
    private BigDecimal hoursPerWeek;
    @Enumerated(EnumType.STRING)
    private PlanPriority priority;
    private Long categoryId;
    private boolean noExam;
    @Enumerated(EnumType.STRING)
    private ExamOnly examOnly;
    @Column(name = "study_days")
    private int dayMask;
    private Instant stoppedAt;

    public static boolean isHalfHourIncrement(BigDecimal hours) {
        return hours.remainder(new BigDecimal("0.5")).signum() == 0;
    }

    public static Plan create(Long userId, Long semesterId, String title, PlanType type,
                              Integer credits, PlanLoadLevel loadLevel, PlanPeriod period,
                              BigDecimal hours, PlanPriority priority, boolean noExam,
                              ExamOnly examOnly, List<Integer> days) {
        if (title == null || title.isBlank() || title.length() > 30 || type == null || priority == null
                || period == null || hours == null || hours.signum() <= 0 || hours.compareTo(BigDecimal.valueOf(60)) > 0
                || !isHalfHourIncrement(hours)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        if (type == PlanType.CLASS
                ? credits == null || credits < 1 || credits > 12 || (noExam && examOnly != null)
                : credits != null || noExam || examOnly != null) {
            throw new BusinessException(ErrorCode.PLAN_INVALID_CLASS_OPTION);
        }

        Plan plan = new Plan();
        plan.userId = userId;
        plan.semesterId = semesterId;
        plan.title = title.strip();
        plan.type = type;
        plan.credits = credits;
        plan.loadLevel = loadLevel == null ? PlanLoadLevel.NORMAL : loadLevel;
        plan.period = period;
        plan.hoursPerWeek = hours;
        plan.priority = priority;
        plan.noExam = noExam;
        plan.examOnly = examOnly;
        for (Integer day : days) {
            if (day == null || day < 0 || day > 6 || (plan.dayMask & (1 << day)) != 0) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }
            plan.dayMask |= 1 << day;
        }
        return plan;
    }

    /** 생성과 동일한 불변식으로 수정하고 식별자와 중단 상태는 보존한다. */
    public void revise(String title, PlanType type, Integer credits, PlanLoadLevel loadLevel, PlanPeriod period,
                       BigDecimal hours, PlanPriority priority, boolean noExam, ExamOnly examOnly, List<Integer> days) {
        Plan valid = create(userId, semesterId, title, type, credits, loadLevel, period, hours, priority, noExam, examOnly, days);
        this.title = valid.title; this.type = valid.type; this.credits = valid.credits;
        this.loadLevel = valid.loadLevel; this.period = valid.period; this.hoursPerWeek = valid.hoursPerWeek;
        this.priority = valid.priority; this.noExam = valid.noExam; this.examOnly = valid.examOnly; this.dayMask = valid.dayMask;
    }

    /** 내 유형 연결. null 이면 "기타". 본인의 유형인지는 PlanService 가 먼저 확인한다. */
    public void assignCategory(Long categoryId) {
        if (categoryId != null && type != PlanType.CUSTOM) throw new BusinessException(ErrorCode.INVALID_INPUT);
        this.categoryId = categoryId;
    }

    public void stop(Instant now) { if (stoppedAt == null) stoppedAt = now; }
    public void restart() { stoppedAt = null; }

    /** 원래 날짜는 유지하며 학기 설정 변경에 따른 주차만 바꾼다. */
    public void recalculateWeeks(int startWeek, int endWeek) {
        if (period.startDate() == null || period.endDate() == null) throw new BusinessException(ErrorCode.INVALID_INPUT);
        this.period = new PlanPeriod(startWeek, endWeek, period.startDate(), period.endDate());
    }

    public List<Integer> studyDays() {
        return IntStream.rangeClosed(0, 6).filter(day -> (dayMask & (1 << day)) != 0).boxed().toList();
    }
}
