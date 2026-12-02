package com.baljaguk.ybsy.global.security.jwt;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

/**
 * 우리 서버가 발급하는 Access JWT 를 만들고 검증한다.
 *
 * <p>서명은 HS256(공유 비밀 키 하나로 서명·검증). 발급도 검증도 이 서버만 하므로 키를 나눠 줄 일이 없어 대칭키로 충분하다.
 * 토큰 안에는 사용자 id(sub)만 넣는다. 이메일 같은 개인정보는 넣지 않는다 (JWT 본문은 암호화가 아니라 Base64 라 누구나 읽을 수 있다).
 *
 * <p>encoder·decoder 를 Spring 빈으로 따로 등록하지 않고 여기 안에 둔다.
 * Google id_token 용 decoder 가 따로 생길 예정이라, {@code JwtDecoder} 빈이 두 개가 되면 어느 것을 주입할지 헷갈리기 때문이다.
 */
@Component
public class JwtTokenProvider {

    private final JwtProperties properties;
    private final Clock clock;
    private final JwtEncoder encoder;
    private final JwtDecoder decoder;

    public JwtTokenProvider(JwtProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;

        SecretKey key = new SecretKeySpec(properties.secretBytes(), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));

        NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        JwtTimestampValidator timestampValidator = new JwtTimestampValidator(); // exp·nbf 확인 (기본 60초 오차 허용)
        timestampValidator.setClock(clock);
        nimbusDecoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                timestampValidator,
                new JwtIssuerValidator(properties.issuer())));
        this.decoder = nimbusDecoder;
    }

    /** 사용자 id 로 Access JWT 를 발급한다. */
    public AccessToken issue(Long userId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.accessTokenTtl());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject(String.valueOf(userId))
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString()) // jti: 토큰마다 다른 값. 같은 초에 두 번 발급해도 토큰이 달라진다
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, expiresAt);
    }

    /**
     * Access JWT 를 검증하고 사용자 id 를 꺼낸다.
     *
     * @throws JwtException 서명이 틀렸거나, 만료됐거나, 발급자가 다르거나, 형식이 깨진 경우
     */
    public Long parseUserId(String token) {
        Jwt jwt = decoder.decode(token);
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new JwtException("sub 가 사용자 id 형식이 아닙니다", e);
        }
    }
}
