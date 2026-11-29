package com.baljaguk.ybsy.domain.auth.google;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.Duration;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * 실제 Google 토큰 엔드포인트를 HTTP 로 부르는 구현.
 * 문서: https://developers.google.com/identity/protocols/oauth2/web-server#exchange-authorization-code
 */
@Slf4j
@Component
public class RestGoogleTokenClient implements GoogleTokenClient {

    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";

    private final GoogleProperties properties;
    private final RestClient restClient;

    public RestGoogleTokenClient(GoogleProperties properties) {
        this.properties = properties;
        // Google 이 느려도 우리 서버 스레드가 오래 묶이지 않도록 시간 제한을 둔다
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public String exchangeCode(String code, String codeVerifier, String redirectUri) {
        if (properties.clientId() == null || properties.clientId().isBlank()) {
            throw new IllegalStateException("GOOGLE_CLIENT_ID 가 설정되지 않았습니다. .env.example 을 참고하세요.");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("code_verifier", codeVerifier); // PKCE: 코드를 가로챈 사람은 이 값을 몰라서 교환할 수 없다
        form.add("redirect_uri", redirectUri);   // 인가 요청 때와 같아야 Google 이 받아 준다
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());

        Map<String, Object> body;
        try {
            body = restClient.post()
                    .uri(TOKEN_ENDPOINT)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
        } catch (RestClientResponseException e) {
            // 400 invalid_grant 등: 코드가 틀렸거나 이미 쓴 코드. 응답 본문·코드 원문은 로그에 남기지 않는다.
            log.info("Google 인가 코드 교환 실패: status={}", e.getStatusCode().value());
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_FAILED);
        } catch (ResourceAccessException e) {
            log.warn("Google 토큰 엔드포인트 연결 실패: {}", e.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_UNAVAILABLE);
        }

        Object idToken = body == null ? null : body.get("id_token");
        if (!(idToken instanceof String value) || value.isBlank()) {
            // scope 에 openid 가 빠지면 id_token 이 안 온다
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_FAILED);
        }
        return value;
    }
}
