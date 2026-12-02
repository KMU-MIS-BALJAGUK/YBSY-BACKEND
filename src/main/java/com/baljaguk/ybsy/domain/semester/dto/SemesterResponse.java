package com.baljaguk.ybsy.domain.semester.dto;

import com.baljaguk.ybsy.domain.semester.entity.Semester;
import com.baljaguk.ybsy.domain.semester.entity.StudyStyle;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 학기 하나와 그 학기 설정. */
public record SemesterResponse(
        @Schema(description = "학기 id")
        Long id,

        @Schema(description = "개강일. null 이면 아직 설정 중인 학기(화면 이름 \"새 학기 (설정 중)\")", example = "2026-09-01",
                nullable = true)
        LocalDate semesterStart,

        @Schema(description = "중간고사 주차 (1~16)", example = "8")
        int midtermWeek,

        @Schema(description = "기말고사 주차 (1~16)", example = "15")
        int finalWeek,

        @Schema(description = "공부 성향", allowableValues = {"steady", "normal", "cram"}, example = "steady")
        StudyStyle studyStyle,

        @Schema(description = "월요일에 쓸 수 있는 시간 (0~24). null 이면 아직 입력 안 함", nullable = true)
        Integer monHours,
        @Schema(nullable = true) Integer tueHours,
        @Schema(nullable = true) Integer wedHours,
        @Schema(nullable = true) Integer thuHours,
        @Schema(nullable = true) Integer friHours,
        @Schema(nullable = true) Integer satHours,
        @Schema(nullable = true) Integer sunHours,

        @Schema(description = "지금 보고 있는 학기인지. 목록에서 정확히 하나만 true")
        boolean current
) {

    public static SemesterResponse of(Semester semester, boolean current) {
        return new SemesterResponse(
                semester.getId(), semester.getSemesterStart(),
                semester.getMidtermWeek(), semester.getFinalWeek(), semester.getStudyStyle(),
                semester.getMonHours(), semester.getTueHours(), semester.getWedHours(), semester.getThuHours(),
                semester.getFriHours(), semester.getSatHours(), semester.getSunHours(),
                current);
    }
}
