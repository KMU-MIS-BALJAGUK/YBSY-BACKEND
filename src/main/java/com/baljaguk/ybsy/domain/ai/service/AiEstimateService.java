package com.baljaguk.ybsy.domain.ai.service;

import com.baljaguk.ybsy.domain.ai.dto.AiEstimateKind;
import com.baljaguk.ybsy.domain.ai.dto.AiEstimateRequest;
import com.baljaguk.ybsy.domain.ai.dto.AiEstimateResponse;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** AI 시간 추천 (FR-10-1, 원본 Edge Function estimate-hours 의 plan·available). 호출 순서와 횟수 차감은 {@link AiCaller}. */
@Service
@RequiredArgsConstructor
public class AiEstimateService {

    private static final int DAYS = 7;
    private static final int MAX_REASON = 140;

    private final AiCaller aiCaller;

    public AiEstimateResponse estimate(Long userId, AiEstimateRequest request) {
        AiCaller.Answer called = aiCaller.call(userId, AiPrompts.of(request));
        JsonNode answer = called.json();
        int remaining = called.remaining();

        String reason = answer.path("reason").asString("").strip();
        if (reason.length() > MAX_REASON) {
            reason = reason.substring(0, MAX_REASON);
        }
        return request.kind() == AiEstimateKind.PLAN
                ? AiEstimateResponse.ofPlan(planHours(answer.path("hours_per_week")), reason, remaining)
                : AiEstimateResponse.ofAvailable(dailyHours(answer.path("daily_hours")), reason, remaining);
    }

    /** 0.5 단위로 반올림하고 0.5~60 으로 맞춘다 (plans.hours_per_week CHECK 와 같은 범위). */
    private BigDecimal planHours(JsonNode value) {
        if (!value.isNumber()) {
            throw AiCaller.badAnswer("hours_per_week");
        }
        double rounded = Math.round(value.asDouble() * 2) / 2.0;
        return BigDecimal.valueOf(Math.clamp(rounded, 0.5, 60.0));
    }

    /** 요일별 정수 7개, 각 0~24, 합계 1 이상. 개수가 다르면 어느 요일인지 알 수 없으므로 고치지 않고 실패로 본다. */
    private List<Integer> dailyHours(JsonNode value) {
        if (!value.isArray() || value.size() != DAYS) {
            throw AiCaller.badAnswer("daily_hours 개수");
        }
        List<Integer> days = new ArrayList<>(DAYS);
        for (JsonNode day : value) {
            days.add(day.isNumber() ? (int) Math.clamp(Math.round(day.asDouble()), 0L, 24L) : 0);
        }
        if (days.stream().allMatch(hours -> hours == 0)) {
            throw AiCaller.badAnswer("daily_hours 합계 0");
        }
        return days;
    }
}
