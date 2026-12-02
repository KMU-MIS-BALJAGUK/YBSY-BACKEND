package com.baljaguk.ybsy.domain.plan.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "plans")
public class Plan extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "semester_id", nullable = false)
    private Long semesterId;

    @Column(nullable = false, length = 30)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlanType type;

    @Column
    private Integer credits;

    @Enumerated(EnumType.STRING)
    @Column(name = "load_level", nullable = false, length = 20)
    private PlanLoadLevel loadLevel;

    @Column(name = "start_week", nullable = false)
    private int startWeek;

    @Column(name = "end_week", nullable = false)
    private int endWeek;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "hours_per_week", nullable = false, precision = 4, scale = 1)
    private BigDecimal hoursPerWeek;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PlanPriority priority;

    @Column(name = "category_id")
    private Long categoryId;

    @Column(name = "no_exam", nullable = false)
    private boolean noExam;

    @Column(name = "exam_only", nullable = false)
    private boolean examOnly;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "study_days", columnDefinition = "json")
    private List<Integer> studyDays;

    @Column(name = "stopped_at")
    private Instant stoppedAt;

    protected Plan() {
    }

    public static Plan create(
            long userId,
            long semesterId,
            String title,
            PlanType type,
            Integer credits,
            PlanLoadLevel loadLevel,
            int startWeek,
            int endWeek,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal hoursPerWeek,
            PlanPriority priority,
            Long categoryId,
            boolean noExam,
            boolean examOnly,
            List<Integer> studyDays) {
        validate(title, type, credits, loadLevel, startWeek, endWeek, startDate, endDate,
                hoursPerWeek, priority, noExam, examOnly);

        Plan plan = new Plan();
        plan.userId = userId;
        plan.semesterId = semesterId;
        plan.title = title;
        plan.type = type;
        plan.credits = credits;
        plan.loadLevel = loadLevel;
        plan.startWeek = startWeek;
        plan.endWeek = endWeek;
        plan.startDate = startDate;
        plan.endDate = endDate;
        plan.hoursPerWeek = hoursPerWeek;
        plan.priority = priority;
        plan.categoryId = categoryId;
        plan.noExam = noExam;
        plan.examOnly = examOnly;
        plan.studyDays = studyDays == null ? null : List.copyOf(studyDays);
        return plan;
    }

    public void update(
            String title,
            PlanType type,
            Integer credits,
            PlanLoadLevel loadLevel,
            int startWeek,
            int endWeek,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal hoursPerWeek,
            PlanPriority priority,
            Long categoryId,
            boolean noExam,
            boolean examOnly,
            List<Integer> studyDays) {
        validate(title, type, credits, loadLevel, startWeek, endWeek, startDate, endDate,
                hoursPerWeek, priority, noExam, examOnly);
        this.title = title;
        this.type = type;
        this.credits = credits;
        this.loadLevel = loadLevel;
        this.startWeek = startWeek;
        this.endWeek = endWeek;
        this.startDate = startDate;
        this.endDate = endDate;
        this.hoursPerWeek = hoursPerWeek;
        this.priority = priority;
        this.categoryId = categoryId;
        this.noExam = noExam;
        this.examOnly = examOnly;
        this.studyDays = studyDays == null ? null : List.copyOf(studyDays);
    }

    public void stop(Instant stoppedAt) {
        this.stoppedAt = stoppedAt;
    }

    public void restart() {
        this.stoppedAt = null;
    }

    private static void validate(
            String title,
            PlanType type,
            Integer credits,
            PlanLoadLevel loadLevel,
            int startWeek,
            int endWeek,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal hoursPerWeek,
            PlanPriority priority,
            boolean noExam,
            boolean examOnly) {
        if (title == null || title.isBlank() || title.length() > 30) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "계획 제목은 1~30자여야 합니다.");
        }
        if (type == null || startWeek < 1 || endWeek > 16 || startWeek > endWeek) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "계획 유형 또는 주차 범위가 올바르지 않습니다.");
        }
        if ((startDate == null) != (endDate == null)
                || (startDate != null && startDate.isAfter(endDate))) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "계획 시작일과 종료일이 올바르지 않습니다.");
        }
        if (hoursPerWeek == null || hoursPerWeek.compareTo(new BigDecimal("0.5")) < 0
                || hoursPerWeek.compareTo(new BigDecimal("60")) > 0
                || hoursPerWeek.multiply(BigDecimal.valueOf(2)).stripTrailingZeros().scale() > 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "주당 시간은 0.5~60 사이의 0.5 단위여야 합니다.");
        }
        if (loadLevel == null || priority == null) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        if (type == PlanType.CLASS && (credits == null || credits < 1 || credits > 12)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "수업 학점은 1~12 사이여야 합니다.");
        }
        if (type != PlanType.CLASS && (credits != null || noExam || examOnly)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT, "학점과 시험 옵션은 수업 계획에만 설정할 수 있습니다.");
        }
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getSemesterId() {
        return semesterId;
    }

    public String getTitle() {
        return title;
    }

    public PlanType getType() {
        return type;
    }

    public Integer getCredits() {
        return credits;
    }

    public PlanLoadLevel getLoadLevel() {
        return loadLevel;
    }

    public int getStartWeek() {
        return startWeek;
    }

    public int getEndWeek() {
        return endWeek;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public BigDecimal getHoursPerWeek() {
        return hoursPerWeek;
    }

    public PlanPriority getPriority() {
        return priority;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public boolean isNoExam() {
        return noExam;
    }

    public boolean isExamOnly() {
        return examOnly;
    }

    public List<Integer> getStudyDays() {
        return studyDays;
    }

    public Instant getStoppedAt() {
        return stoppedAt;
    }
}
