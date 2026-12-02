package com.baljaguk.ybsy.domain.auth.google;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Google OAuth 클라이언트 설정 ({@code app.google.*}). 값은 Google Cloud Console 에서 만든 "웹 애플리케이션" 클라이언트.
 *
 * @param clientId            id_token 의 aud 와 비교한다
 * @param clientSecret        인가 코드를 교환할 때만 쓴다. 서버 밖으로 나가지 않는다
 * @param allowedRedirectUris 프론트가 보낼 수 있는 redirectUri 목록
 */
@ConfigurationProperties(prefix = "app.google")
public record GoogleProperties(String clientId, String clientSecret, List<String> allowedRedirectUris) {

    public GoogleProperties {
        allowedRedirectUris = allowedRedirectUris == null ? List.of() : List.copyOf(allowedRedirectUris);
    }

    public boolean isAllowedRedirectUri(String redirectUri) {
        return allowedRedirectUris.contains(redirectUri);
    }
}
