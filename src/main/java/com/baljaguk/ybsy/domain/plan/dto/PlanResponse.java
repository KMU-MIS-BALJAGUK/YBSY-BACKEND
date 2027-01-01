package com.baljaguk.ybsy.domain.plan.dto;

import com.baljaguk.ybsy.domain.plan.entity.ExamOnly;
import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPeriod;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record PlanResponse(
        Long id, String title, PlanType type, Integer credits, PlanLoadLevel loadLevel,
        int startWeek, int endWeek, LocalDate startDate, LocalDate endDate,
        BigDecimal hoursPerWeek, PlanPriority priority, Long categoryId,
        boolean noExam, ExamOnly examOnly, List<Integer> studyDays, Instant stoppedAt, Instant createdAt, Instant updatedAt) {

    public static PlanResponse from(Plan plan) {
        PlanPeriod period = plan.getPeriod();
        return new PlanResponse(plan.getId(), plan.getTitle(), plan.getType(), plan.getCredits(),
                plan.getLoadLevel(), period.startWeek(), period.endWeek(), period.startDate(), period.endDate(),
                plan.getHoursPerWeek(), plan.getPriority(), plan.getCategoryId(), plan.isNoExam(),
                plan.getExamOnly(), plan.studyDays(), plan.getStoppedAt(), plan.getCreatedAt(), plan.getUpdatedAt());
    }
}
