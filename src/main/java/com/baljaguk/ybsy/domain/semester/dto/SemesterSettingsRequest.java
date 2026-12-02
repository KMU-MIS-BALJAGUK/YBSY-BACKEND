package com.baljaguk.ybsy.domain.semester.dto;

import com.baljaguk.ybsy.domain.semester.entity.DailyHours;
import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.stream.Stream;

/**
 * PUT /semesters/current. 학기 설정 전체 (원본 화면 schemas.ts semesterSchema 와 같은 규칙).
 * 화면은 항상 모든 칸을 한꺼번에 저장하므로 모든 칸이 필수다.
 */
public record SemesterSettingsRequest(
        @Schema(description = "개강일. 이 날부터 7일씩 1주차, 2주차로 센다", example = "2026-09-01")
        @NotNull(message = "개강일을 고르세요.")
        LocalDate semesterStart,

        @Schema(description = "중간고사 주차 (1~16)", example = "8")
        @NotNull(message = "시험 주차를 고르세요.")
        @Min(value = 1, message = "1주차 이후로 고르세요.")
        @Max(value = Semester.LAST_WEEK, message = "16주차 이내로 고르세요.")
        Integer midtermWeek,

        @Schema(description = "기말고사 주차 (1~16, 중간고사보다 뒤)", example = "15")
        @NotNull(message = "시험 주차를 고르세요.")
        @Min(value = 1, message = "1주차 이후로 고르세요.")
        @Max(value = Semester.LAST_WEEK, message = "16주차 이내로 고르세요.")
        Integer finalWeek,

        @Schema(description = "공부 성향", allowableValues = {"steady", "normal", "cram"}, example = "steady")
        @NotNull(message = "공부 성향을 고르세요.")
        StudyStyle studyStyle,

        @Schema(description = "월요일에 쓸 수 있는 시간 (0~24)", example = "6") @NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer monHours,
        @Schema(example = "6") @NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer tueHours,
        @Schema(example = "6") @NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer wedHours,
        @Schema(example = "6") @NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer thuHours,
        @Schema(example = "6") @NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer friHours,
        @Schema(example = "10") @NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer satHours,
        @Schema(example = "10") @NotNull @Min(0) @Max(DailyHours.MAX_PER_DAY) Integer sunHours
) {

    /*
     * 여러 칸을 함께 봐야 하는 규칙은 @AssertTrue 메서드로 검사한다. 검사 대상 칸이 비어 있으면 true 를 돌려
     * 그 칸의 @NotNull 오류 하나만 나가게 한다. 실패하면 fieldErrors 의 field 가 메서드 이름에서 is 를 뺀 이름이 된다.
     */

    /** 원본 refine: 기말고사는 중간고사보다 뒤. */
    @Schema(hidden = true)
    @AssertTrue(message = "기말고사는 중간고사보다 뒤 주차로 고르세요.")
    public boolean isFinalWeekAfterMidterm() {
        return midtermWeek == null || finalWeek == null || midtermWeek < finalWeek;
    }

    /** 원본 refine + available_hours CHECK(1~168): 한 주 합계 1시간 이상. */
    @Schema(hidden = true)
    @AssertTrue(message = "한 주에 쓸 수 있는 시간이 1시간 이상이어야 해요.")
    public boolean isWeeklyHoursPositive() {
        if (Stream.of(monHours, tueHours, wedHours, thuHours, friHours, satHours, sunHours).anyMatch(h -> h == null)) {
            return true;
        }
        return monHours + tueHours + wedHours + thuHours + friHours + satHours + sunHours >= DailyHours.MIN_WEEKLY_TOTAL;
    }

    public DailyHours dailyHours() {
        return new DailyHours(monHours, tueHours, wedHours, thuHours, friHours, satHours, sunHours);
    }
}
