package com.baljaguk.ybsy.domain.ai.service;

import com.baljaguk.ybsy.domain.ai.claude.ClaudeClient;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * 모든 AI 추천이 같이 쓰는 순서: 키 확인 → 횟수 차감 → Claude 호출. 호출이 실패해도 횟수는 돌려주지 않는다 (원본과 같음).
 * 여기에는 {@code @Transactional} 을 붙이지 않는다. 붙이면 Claude 를 기다리는 동안 DB 연결을 잡고 있게 된다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class AiCaller {

    private final AiQuotaService aiQuotaService;
    private final ClaudeClient claudeClient;
    private final ObjectMapper objectMapper;

    /** @param remaining 오늘 남은 횟수 */
    record Answer(JsonNode json, int remaining) {
    }

    Answer call(Long userId, ClaudeClient.Prompt prompt) {
        if (!claudeClient.isAvailable()) {
            throw new BusinessException(ErrorCode.AI_UNAVAILABLE);
        }
        int remaining = consumeQuota(userId);
        return new Answer(parse(claudeClient.ask(prompt)), remaining);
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

    static BusinessException badAnswer(String what) {
        log.warn("Claude 답의 모양이 다름: {}", what);
        return new BusinessException(ErrorCode.AI_FAILED);
    }
}
