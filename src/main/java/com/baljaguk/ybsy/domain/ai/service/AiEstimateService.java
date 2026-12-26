package com.baljaguk.ybsy.domain.ai.service;

import com.baljaguk.ybsy.domain.ai.claude.ClaudeClient;
import com.baljaguk.ybsy.domain.ai.dto.AiEstimateKind;
import com.baljaguk.ybsy.domain.ai.dto.AiEstimateRequest;
import com.baljaguk.ybsy.domain.ai.dto.AiEstimateResponse;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * AI 시간 추천 (FR-10-1, 원본 Edge Function estimate-hours 의 plan·available).
 * 여기에는 {@code @Transactional} 을 붙이지 않는다. 붙이면 Claude 를 기다리는 동안 DB 연결을 잡고 있게 된다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AiEstimateService {

    private static final int DAYS = 7;
    private static final int MAX_REASON = 140;

    private final AiQuotaService aiQuotaService;
    private final ClaudeClient claudeClient;
    private final ObjectMapper objectMapper;

    /** 키 확인 → 횟수 차감 → Claude 호출. 호출이 실패해도 횟수는 돌려주지 않는다 (원본과 같음). */
    public AiEstimateResponse estimate(Long userId, AiEstimateRequest request) {
        if (!claudeClient.isAvailable()) {
            throw new BusinessException(ErrorCode.AI_UNAVAILABLE);
        }
        int remaining = consumeQuota(userId);
        JsonNode answer = parse(claudeClient.ask(AiPrompts.of(request)));

        String reason = answer.path("reason").asString("").strip();
        if (reason.length() > MAX_REASON) {
            reason = reason.substring(0, MAX_REASON);
        }
        return request.kind() == AiEstimateKind.PLAN
                ? AiEstimateResponse.ofPlan(planHours(answer.path("hours_per_week")), reason, remaining)
                : AiEstimateResponse.ofAvailable(dailyHours(answer.path("daily_hours")), reason, remaining);
    }

    private int consumeQuota(Long userId) {
        try {
            return aiQuotaService.consume(userId);
        } catch (DataIntegrityViolationException e) {
            // 탈퇴했지만 Access 토큰이 아직 안 끝난 사용자: users FK 에 걸린다. GET /me 처럼 404
            throw new BusinessException(ErrorCode.NOT_FOUND);
        }
    }

    private JsonNode parse(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (JacksonException e) {
            throw badAnswer("JSON 아님"); // 원문은 사용자 글이 섞일 수 있어 남기지 않는다
        }
    }

    /** 0.5 단위로 반올림하고 0.5~60 으로 맞춘다 (plans.hours_per_week CHECK 와 같은 범위). */
    private BigDecimal planHours(JsonNode value) {
        if (!value.isNumber()) {
            throw badAnswer("hours_per_week");
        }
        double rounded = Math.round(value.asDouble() * 2) / 2.0;
        return BigDecimal.valueOf(Math.clamp(rounded, 0.5, 60.0));
    }

    /** 요일별 정수 7개, 각 0~24, 합계 1 이상. 개수가 다르면 어느 요일인지 알 수 없으므로 고치지 않고 실패로 본다. */
    private List<Integer> dailyHours(JsonNode value) {
        if (!value.isArray() || value.size() != DAYS) {
            throw badAnswer("daily_hours 개수");
        }
        List<Integer> days = new ArrayList<>(DAYS);
        for (JsonNode day : value) {
            days.add(day.isNumber() ? (int) Math.clamp(Math.round(day.asDouble()), 0L, 24L) : 0);
        }
        if (days.stream().allMatch(hours -> hours == 0)) {
            throw badAnswer("daily_hours 합계 0");
        }
        return days;
    }

    private BusinessException badAnswer(String what) {
        log.warn("Claude 답의 모양이 다름: {}", what);
        return new BusinessException(ErrorCode.AI_FAILED);
    }
}
