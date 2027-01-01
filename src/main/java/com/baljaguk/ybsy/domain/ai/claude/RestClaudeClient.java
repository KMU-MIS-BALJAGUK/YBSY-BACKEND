package com.baljaguk.ybsy.domain.ai.claude;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

/**
 * Claude Messages API 를 HTTP 로 부르는 구현.
 * 문서: https://platform.claude.com/docs/en/api/messages
 */
@Slf4j
@Component
public class RestClaudeClient implements ClaudeClient {

    private static final String API_VERSION = "2026-10-21";

    private final ClaudeProperties properties;
    private final RestClient restClient;

    public RestClaudeClient(ClaudeProperties properties) {
        this.properties = properties;
        // SimpleClientHttpRequestFactory 는 POST 의 401 응답을 연결 오류로 바꿔 버려 상태 코드를 볼 수 없다. JDK HttpClient 를 쓴다.
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(properties.readTimeout());
        this.restClient = RestClient.builder().baseUrl(properties.baseUrl()).requestFactory(factory).build();
    }

    @Override
    public boolean isAvailable() {
        return properties.hasApiKey();
    }

    @Override
    public String ask(Prompt prompt) {
        Map<String, Object> request = Map.of(
                "model", properties.model(),
                "max_tokens", prompt.maxTokens(),
                "system", prompt.system(),
                "output_config", Map.of(
                        "effort", "low",
                        "format", Map.of("type", "json_schema", "schema", prompt.jsonSchema())),
                "messages", List.of(Map.of("role", "user", "content", content(prompt))));

        JsonNode response;
        try {
            response = restClient.post()
                    .uri("/v1/messages")
                    .header("x-api-key", properties.apiKey())
                    .header("anthropic-version", API_VERSION)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(JsonNode.class);
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("Claude 호출 실패: kind={}, status={}", prompt.label(), status); // 응답 본문은 남기지 않는다
            throw new BusinessException(switch (status) {
                case 429 -> ErrorCode.AI_RATE_LIMITED;
                case 401, 403 -> ErrorCode.AI_UNAVAILABLE; // 우리 키 문제. 사용자가 다시 눌러도 소용없다
                default -> ErrorCode.AI_FAILED;
            });
        } catch (RestClientException e) {
            // 연결 실패, 시간 초과, JSON 이 아닌 응답
            log.warn("Claude 응답을 받지 못함: kind={}, cause={}", prompt.label(), e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AI_FAILED);
        }
        return readText(prompt.label(), response);
    }

    /** 글만 있으면 글자 그대로, 이미지가 있으면 이미지 → 글 순서의 블록 목록으로 보낸다. */
    private Object content(Prompt prompt) {
        if (prompt.image() == null) {
            return prompt.user();
        }
        return List.of(
                Map.of("type", "image", "source", Map.of(
                        "type", "base64", "media_type", prompt.image().mediaType(), "data", prompt.image().data())),
                Map.of("type", "text", "text", prompt.user()));
    }

    private String readText(String label, JsonNode response) {
        if (response == null) {
            throw new BusinessException(ErrorCode.AI_FAILED);
        }
        JsonNode usage = response.path("usage");
        String stopReason = response.path("stop_reason").asString("");
        log.info("Claude 사용량: kind={}, model={}, input={}, output={}, stop={}", label, properties.model(),
                usage.path("input_tokens").asInt(0), usage.path("output_tokens").asInt(0), stopReason);

        // 200 이어도 거절했거나 답이 잘렸을 수 있다. 내용을 읽기 전에 끝난 이유부터 본다.
        if ("refusal".equals(stopReason)) {
            throw new BusinessException(ErrorCode.AI_REFUSED);
        }
        if (!"end_turn".equals(stopReason)) {
            throw new BusinessException(ErrorCode.AI_FAILED);
        }
        // 앞에 thinking 블록이 올 수 있어 첫 번째가 아니라 종류로 찾는다
        for (JsonNode block : response.path("content")) {
            if ("text".equals(block.path("type").asString(""))) {
                return block.path("text").asString("");
            }
        }
        throw new BusinessException(ErrorCode.AI_FAILED);
    }
}
