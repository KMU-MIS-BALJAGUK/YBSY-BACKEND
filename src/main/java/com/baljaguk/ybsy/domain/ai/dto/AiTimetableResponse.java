package com.baljaguk.ybsy.domain.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 시간표에서 읽은 수업. 저장하지 않으므로 사용자가 고친 뒤 POST /plans/bulk 로 저장한다. */
public record AiTimetableResponse(
        @Schema(description = "읽은 수업 (15개까지, 이름이 같으면 하나). 못 읽으면 빈 배열") List<TimetableClass> classes,
        @Schema(description = "오늘 남은 횟수", example = "19") int remaining
) {

    public record TimetableClass(
            @Schema(description = "과목명 (30자까지)", example = "자료구조") String title,
            @Schema(description = "학점 1~12. 안 보이면 null", example = "3", nullable = true) Integer credits,
            @Schema(description = "요일과 시간 (60자까지). 안 보이면 null", example = "월3 수3", nullable = true) String schedule
    ) {
    }
}
