package com.baljaguk.ybsy.domain.plan.dto;

import com.baljaguk.ybsy.domain.plan.entity.Plan;
import com.baljaguk.ybsy.domain.plan.entity.PlanLoadLevel;
import com.baljaguk.ybsy.domain.plan.entity.PlanPriority;
import com.baljaguk.ybsy.domain.plan.entity.PlanType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PlanResponse(
        Long id,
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
        List<Integer> studyDays,
        LocalDateTime stoppedAt) {

    public static PlanResponse from(Plan plan) {
        return new PlanResponse(
                plan.getId(), plan.getTitle(), plan.getType(), plan.getCredits(), plan.getLoadLevel(),
                plan.getStartWeek(), plan.getEndWeek(), plan.getStartDate(), plan.getEndDate(),
                plan.getHoursPerWeek(), plan.getPriority(), plan.getCategoryId(), plan.isNoExam(),
                plan.isExamOnly(), plan.getStudyDays(), plan.getStoppedAt());
    }
}
