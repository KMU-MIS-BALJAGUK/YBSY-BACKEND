package com.baljaguk.ybsy.domain.ai.claude;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Claude API 설정 ({@code app.claude.*}).
 *
 * @param apiKey      비어 있어도 서버는 뜬다. AI 추천만 503 이 된다
 * @param model       비용 때문에 Haiku 로 정했다 (원본 팀 결정)
 * @param readTimeout 답을 기다리는 최대 시간. 글을 만드는 API 라 Google 로그인(5초)보다 길다
 */
@ConfigurationProperties(prefix = "app.claude")
public record ClaudeProperties(
        String apiKey,
        @DefaultValue("https://api.anthropic.com") String baseUrl,
        @DefaultValue("claude-haiku-5-5") String model,
        @DefaultValue("30s") Duration readTimeout) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}
