package com.baljaguk.ybsy.domain.ai.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;

/**
 * AI 추천 결과. 저장하지 않으므로 사용자가 고른 뒤 계획·학기 설정 API 로 저장한다.
 * 요일별 시간은 kind 가 available 일 때만 있고, 이름이 PUT /semesters/current 와 같다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AiEstimateResponse(
        @Schema(description = "주당 시간. plan 은 0.5 단위 0.5~60, available 은 요일별 시간의 합", example = "5.5")
        BigDecimal hoursPerWeek,
        @Schema(description = "available 일 때만", example = "8") Integer monHours,
        @Schema(description = "available 일 때만", example = "3") Integer tueHours,
        @Schema(description = "available 일 때만", example = "8") Integer wedHours,
        @Schema(description = "available 일 때만", example = "3") Integer thuHours,
        @Schema(description = "available 일 때만", example = "8") Integer friHours,
        @Schema(description = "available 일 때만", example = "5") Integer satHours,
        @Schema(description = "available 일 때만", example = "5") Integer sunHours,
        @Schema(description = "추천 이유 한 문장 (140자까지)") String reason,
        @Schema(description = "오늘 남은 횟수", example = "19") int remaining
) {

    public static AiEstimateResponse ofPlan(BigDecimal hoursPerWeek, String reason, int remaining) {
        return new AiEstimateResponse(hoursPerWeek, null, null, null, null, null, null, null, reason, remaining);
    }

    /** @param days 월요일부터 일요일까지 7개 */
    public static AiEstimateResponse ofAvailable(List<Integer> days, String reason, int remaining) {
        int total = days.stream().mapToInt(Integer::intValue).sum();
        return new AiEstimateResponse(BigDecimal.valueOf(total), days.get(0), days.get(1), days.get(2), days.get(3),
                days.get(4), days.get(5), days.get(6), reason, remaining);
    }
}
