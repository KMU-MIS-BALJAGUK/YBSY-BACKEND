package com.baljaguk.ybsy.domain.ai.claude;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 실제 Claude 대신 내 컴퓨터에 띄운 가짜 HTTP 서버로, 보내는 요청과 응답 처리를 확인한다. */
class RestClaudeClientTest {

    private static final ClaudeClient.Prompt PROMPT =
            new ClaudeClient.Prompt("plan", "시스템 글", "사용자 글", Map.of("type", "object"));

    private final CountDownLatch release = new CountDownLatch(1);
    private HttpServer server;
    private int status = 200;
    private String responseBody = "";
    private boolean hang;
    private String path;
    private com.sun.net.httpserver.Headers headers;
    private String requestBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            path = exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath();
            headers = exchange.getRequestHeaders();
            requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if (hang) await();
            byte[] body = responseBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        release.countDown();
        server.stop(0);
    }

    @Test
    @DisplayName("모델·헤더·답 형식을 담아 보내고, thinking 블록을 건너뛰어 글을 읽는다")
    void ask() {
        // given
        responseBody = answer("end_turn", """
                {"type":"thinking","thinking":"","signature":"s"},{"type":"text","text":"{\\"a\\":1}"}""");

        // when
        String text = client(Duration.ofSeconds(5)).ask(PROMPT);

        // then
        assertThat(text).isEqualTo("{\"a\":1}");
        assertThat(path).isEqualTo("POST /v1/messages");
        assertThat(headers.getFirst("x-api-key")).isEqualTo("test-key");
        assertThat(headers.getFirst("anthropic-version")).isEqualTo("2026-10-21");
        JsonNode sent = JsonMapper.shared().readTree(requestBody);
        assertThat(sent.path("model").asString()).isEqualTo("claude-haiku-5-5");
        assertThat(sent.path("max_tokens").asInt()).isEqualTo(2000);
        assertThat(sent.path("system").asString()).isEqualTo("시스템 글");
        assertThat(sent.path("messages").path(0).path("role").asString()).isEqualTo("user");
        assertThat(sent.path("messages").path(0).path("content").asString()).isEqualTo("사용자 글");
        assertThat(sent.path("output_config").path("effort").asString()).isEqualTo("low");
        assertThat(sent.path("output_config").path("format").path("type").asString()).isEqualTo("json_schema");
        assertThat(sent.path("output_config").path("format").path("schema").path("type").asString()).isEqualTo("object");
    }

    @Test
    @DisplayName("이미지가 있으면 이미지 → 글 순서의 블록으로 보낸다")
    void askWithImage() {
        // given
        responseBody = answer("end_turn", "{\"type\":\"text\",\"text\":\"{}\"}");

        // when
        client(Duration.ofSeconds(5)).ask(new ClaudeClient.Prompt("timetable", "시스템 글", "사용자 글",
                Map.of("type", "object"), 4000, new ClaudeClient.Image("image/png", "aGVsbG8=")));

        // then
        JsonNode sent = JsonMapper.shared().readTree(requestBody);
        JsonNode content = sent.path("messages").path(0).path("content");
        assertThat(sent.path("max_tokens").asInt()).isEqualTo(4000);
        assertThat(content.size()).isEqualTo(2);
        assertThat(content.path(0).path("type").asString()).isEqualTo("image");
        assertThat(content.path(0).path("source").path("type").asString()).isEqualTo("base64");
        assertThat(content.path(0).path("source").path("media_type").asString()).isEqualTo("image/png");
        assertThat(content.path(0).path("source").path("data").asString()).isEqualTo("aGVsbG8=");
        assertThat(content.path(1).path("type").asString()).isEqualTo("text");
        assertThat(content.path(1).path("text").asString()).isEqualTo("사용자 글");
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({"429,AI_RATE_LIMITED", "401,AI_UNAVAILABLE", "403,AI_UNAVAILABLE", "400,AI_FAILED", "500,AI_FAILED", "529,AI_FAILED"})
    @DisplayName("Claude 의 오류 상태를 우리 오류 코드로 바꾼다")
    void errorStatus(int claudeStatus, ErrorCode expected) {
        // given
        status = claudeStatus;
        responseBody = "{\"type\":\"error\",\"error\":{\"type\":\"x\",\"message\":\"x\"}}";

        // when & then
        assertFails(client(Duration.ofSeconds(5)), expected);
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({"refusal,AI_REFUSED", "max_tokens,AI_FAILED"})
    @DisplayName("200 이어도 거절했거나 답이 잘렸으면 쓰지 않는다")
    void stopReason(String stopReason, ErrorCode expected) {
        // given
        responseBody = answer(stopReason, "{\"type\":\"text\",\"text\":\"{}\"}");

        // when & then
        assertFails(client(Duration.ofSeconds(5)), expected);
    }

    @Test
    @DisplayName("글이 없거나 JSON 이 아닌 응답은 AI_FAILED")
    void brokenResponse() {
        ClaudeClient client = client(Duration.ofSeconds(5));
        for (String body : List.of(answer("end_turn", ""), "<html>", "")) {
            responseBody = body;
            assertFails(client, ErrorCode.AI_FAILED);
        }
    }

    @Test
    @DisplayName("제한 시간 안에 답이 없으면 기다리기를 멈추고 AI_FAILED")
    void timeout() {
        // given
        hang = true;

        // when & then
        assertFails(client(Duration.ofMillis(300)), ErrorCode.AI_FAILED);
    }

    @Test
    @DisplayName("API 키가 비어 있으면 쓸 수 없다고 알려 준다")
    void availability() {
        assertThat(client(Duration.ofSeconds(1)).isAvailable()).isTrue();
        assertThat(new RestClaudeClient(properties("", Duration.ofSeconds(1))).isAvailable()).isFalse();
    }

    private RestClaudeClient client(Duration timeout) {
        return new RestClaudeClient(properties("test-key", timeout));
    }

    private ClaudeProperties properties(String key, Duration timeout) {
        return new ClaudeProperties(key, "http://localhost:" + server.getAddress().getPort(), "claude-haiku-5-5", timeout);
    }

    private static String answer(String stopReason, String content) {
        return "{\"content\":[" + content + "],\"stop_reason\":\"" + stopReason
                + "\",\"usage\":{\"input_tokens\":10,\"output_tokens\":5}}";
    }

    private static void assertFails(ClaudeClient client, ErrorCode expected) {
        assertThatThrownBy(() -> client.ask(PROMPT)).isInstanceOfSatisfying(BusinessException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(expected));
    }

    private void await() {
        try {
            release.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
