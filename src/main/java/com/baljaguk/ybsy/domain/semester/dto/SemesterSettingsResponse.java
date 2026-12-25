package com.baljaguk.ybsy.domain.semester.dto;

import com.baljaguk.ybsy.domain.plan.service.PlanWeekRecalculationService;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 학기 설정 응답에 주차 재계산 결과를 추가한다. */
public record SemesterSettingsResponse(
        Long id, LocalDate semesterStart, int midtermWeek, int finalWeek, StudyStyle studyStyle,
        Integer monHours, Integer tueHours, Integer wedHours, Integer thuHours, Integer friHours,
        Integer satHours, Integer sunHours, boolean current,
        @Schema(description = "주차가 변경된 날짜 기반 계획 수") int recalculatedPlanCount,
        @Schema(description = "새 학기 범위 밖이라 기존 주차를 유지한 계획 수") int outsidePlanCount) {
    public static SemesterSettingsResponse of(Semester semester, PlanWeekRecalculationService.Result result) {
        SemesterResponse s = SemesterResponse.of(semester, true);
        return new SemesterSettingsResponse(s.id(), s.semesterStart(), s.midtermWeek(), s.finalWeek(), s.studyStyle(),
                s.monHours(), s.tueHours(), s.wedHours(), s.thuHours(), s.friHours(), s.satHours(), s.sunHours(),
                true, result.recalculatedPlanCount(), result.outsidePlanCount());
    }
}
