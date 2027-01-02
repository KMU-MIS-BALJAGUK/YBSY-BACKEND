package com.baljaguk.ybsy.domain.semester.dto;

import com.baljaguk.ybsy.domain.semester.entity.DailyHours;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Objects;

/** POST /semesters/current/import. */
public record SemesterImportRequest(
        @Schema(description = "true 면 시험 주차와 요일별 시간도 파일 값으로 바꾼다", example = "true")
        @NotNull(message = "설정도 바꿀지 고르세요.")
        Boolean withSettings,

        @Schema(description = "내려받은 .json 파일 내용 그대로")
        @NotNull(message = "불러올 파일을 고르세요.")
        @Valid
        SemesterFile file
) {

    // 아래 두 규칙은 설정을 실제로 바꿀 때만 본다. 계획만 가져올 때 쓰지 않을 값 때문에 막지 않는다.

    @Schema(hidden = true)
    @AssertTrue(message = "파일의 기말고사가 중간고사보다 뒤 주차여야 해요.")
    public boolean isFinalWeekAfterMidterm() {
        SemesterFile.Settings settings = settingsToApply();
        return settings == null || settings.midtermWeek() == null || settings.finalWeek() == null
                || settings.midtermWeek() < settings.finalWeek();
    }

    @Schema(hidden = true)
    @AssertTrue(message = "파일의 한 주에 쓸 수 있는 시간이 1시간 이상이어야 해요.")
    public boolean isWeeklyHoursPositive() {
        SemesterFile.Settings settings = settingsToApply();
        List<Integer> hours = settings == null ? null : settings.dailyHours();
        return hours == null || hours.stream().filter(Objects::nonNull).mapToLong(Integer::longValue).sum()
                >= DailyHours.MIN_WEEKLY_TOTAL;
    }

    private SemesterFile.Settings settingsToApply() {
        return Boolean.TRUE.equals(withSettings) && file != null ? file.semester() : null;
    }
}
