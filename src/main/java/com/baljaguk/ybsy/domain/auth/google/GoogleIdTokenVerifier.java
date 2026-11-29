package com.baljaguk.ybsy.domain.auth.google;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import java.time.Clock;
import java.util.Collection;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;

/**
 * Google 이 준 id_token 을 검증한다.
 * 문서: https://developers.google.com/identity/openid-connect/openid-connect#validatinganidtoken
 *
 * <ul>
 *   <li>서명: Google 공개키(JWKS)로 확인. 공개키는 처음 쓸 때 받아 와서 캐시한다.</li>
 *   <li>iss: Google 이 발급했는지</li>
 *   <li>aud: <b>우리 앱</b>(client_id)에게 발급됐는지. 다른 앱용 토큰을 들고 와도 거부한다.</li>
 *   <li>exp: 만료되지 않았는지</li>
 *   <li>email_verified: 이메일 소유가 확인된 계정인지</li>
 * </ul>
 */
@Component
public class GoogleIdTokenVerifier {

    private static final String GOOGLE_JWKS_URI = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> GOOGLE_ISSUERS = Set.of("https://accounts.google.com", "accounts.google.com");

    private final NimbusJwtDecoder decoder;

    @Autowired
    public GoogleIdTokenVerifier(GoogleProperties properties, Clock clock) {
        this(NimbusJwtDecoder.withJwkSetUri(GOOGLE_JWKS_URI).build(), properties.clientId(), clock);
    }

    /** 테스트용: 우리가 만든 키로 서명한 가짜 id_token 을 검증할 수 있게 decoder 를 바꿔 끼운다. */
    GoogleIdTokenVerifier(NimbusJwtDecoder decoder, String clientId, Clock clock) {
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator();
        timestampValidator.setClock(clock);
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestampValidator,
                new JwtClaimValidator<Object>(JwtClaimNames.ISS, iss -> iss != null && GOOGLE_ISSUERS.contains(iss.toString())),
                new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(clientId))));
        this.decoder = decoder;
    }

    public GoogleUser verify(String idToken) {
        Jwt jwt;
        try {
            jwt = decoder.decode(idToken);
        } catch (JwtException e) {
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_FAILED);
        }

        String email = jwt.getClaimAsString("email");
        if (jwt.getSubject() == null || email == null || email.isBlank()) {
            // scope 에 email 이 빠진 경우
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_FAILED);
        }
        if (!isEmailVerified(jwt.getClaim("email_verified"))) {
            throw new BusinessException(ErrorCode.AUTH_GOOGLE_EMAIL_NOT_VERIFIED);
        }
        return new GoogleUser(jwt.getSubject(), email, jwt.getClaimAsString("name"));
    }

    /** Google 은 보통 true(불리언)를 주지만, 예전 형식인 "true"(문자열)도 받아 준다. */
    private static boolean isEmailVerified(Object value) {
        return Boolean.TRUE.equals(value) || "true".equals(value);
    }
}
