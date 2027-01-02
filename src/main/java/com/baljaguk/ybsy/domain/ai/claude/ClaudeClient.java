package com.baljaguk.ybsy.domain.ai.claude;

import java.util.Map;

/** Claude 호출. 테스트에서 가짜로 바꿀 수 있게 인터페이스로 둔다. */
public interface ClaudeClient {

    /** API 키가 있어 부를 수 있는지. 횟수를 쓰기 전에 확인한다. */
    boolean isAvailable();

    /**
     * 한 번 묻고, 스키마에 맞춘 JSON 글자를 돌려받는다.
     *
     * @throws com.baljaguk.ybsy.global.error.BusinessException AI_RATE_LIMITED, AI_REFUSED, AI_UNAVAILABLE, AI_FAILED
     */
    String ask(Prompt prompt);

    /**
     * @param label      로그에 남길 이름 (사용자 글을 대신함)
     * @param system     역할과 규칙
     * @param user       사용자 글
     * @param jsonSchema 답의 형식
     * @param maxTokens  답의 최대 길이. 생각하는 토큰도 포함되므로 여유를 둔다
     * @param image      같이 보여 줄 이미지. 없으면 null
     */
    record Prompt(String label, String system, String user, Map<String, Object> jsonSchema, int maxTokens, Image image) {

        private static final int DEFAULT_MAX_TOKENS = 2000; // 원본과 같은 값

        public Prompt(String label, String system, String user, Map<String, Object> jsonSchema) {
            this(label, system, user, jsonSchema, DEFAULT_MAX_TOKENS, null);
        }
    }

    /**
     * @param mediaType image/jpeg 등
     * @param data      base64
     */
    record Image(String mediaType, String data) {
    }
}
