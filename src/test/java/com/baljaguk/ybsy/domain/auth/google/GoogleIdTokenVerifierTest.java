package com.baljaguk.ybsy.domain.auth.google;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * 진짜 Google 대신, 테스트에서 RSA 키를 하나 만들어 "Google 인 척" id_token 에 서명한다.
 * 검증기는 그 공개키로 확인하게 바꿔 끼운다. 그래서 인터넷 없이도 검증 규칙을 모두 확인할 수 있다.
 */
class GoogleIdTokenVerifierTest {

    private static final String CLIENT_ID = "our-client-id";
    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");

    private static RSAPublicKey publicKey;
    private static NimbusJwtEncoder fakeGoogle;

    @BeforeAll
    static void createKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keyPair = generator.generateKeyPair();
        publicKey = (RSAPublicKey) keyPair.getPublic();
        RSAKey jwk = new RSAKey.Builder(publicKey).privateKey((RSAPrivateKey) keyPair.getPrivate()).build();
        fakeGoogle = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk)));
    }

    @Test
    @DisplayName("올바른 id_token 이면 sub · 이메일 · 이름을 꺼낸다")
    void valid() {
        GoogleUser user = verifier().verify(idToken(c -> {}));

        assertThat(user).isEqualTo(new GoogleUser("google-sub-1", "me@gmail.com", "박승수"));
    }

    @Test
    @DisplayName("이름(name)이 없는 토큰도 받는다. 이름은 null")
    void withoutName() {
        GoogleUser user = verifier().verify(idToken(c -> c.claims(claims -> claims.remove("name"))));

        assertThat(user.name()).isNull();
    }

    @Test
    @DisplayName("iss 가 https 없는 accounts.google.com 이어도 받는다")
    void issuerWithoutScheme() {
        GoogleUser user = verifier().verify(idToken(c -> c.issuer("accounts.google.com")));

        assertThat(user.sub()).isEqualTo("google-sub-1");
    }

    @Test
    @DisplayName("다른 앱(aud)에게 발급된 토큰은 거부한다")
    void wrongAudience() {
        assertFails(idToken(c -> c.audience(List.of("someone-elses-app"))), ErrorCode.AUTH_GOOGLE_FAILED);
    }

    @Test
    @DisplayName("Google 이 아닌 곳(iss)에서 발급된 토큰은 거부한다")
    void wrongIssuer() {
        assertFails(idToken(c -> c.issuer("https://evil.example.com")), ErrorCode.AUTH_GOOGLE_FAILED);
    }

    @Test
    @DisplayName("만료된 토큰은 거부한다")
    void expired() {
        assertFails(idToken(c -> c.issuedAt(NOW.minus(Duration.ofHours(2))).expiresAt(NOW.minus(Duration.ofHours(1)))),
                ErrorCode.AUTH_GOOGLE_FAILED);
    }

    @Test
    @DisplayName("이메일 인증이 안 된 계정은 거부한다")
    void emailNotVerified() {
        assertFails(idToken(c -> c.claim("email_verified", false)), ErrorCode.AUTH_GOOGLE_EMAIL_NOT_VERIFIED);
    }

    @Test
    @DisplayName("다른 키로 서명된 토큰은 거부한다")
    void wrongSignature() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        RSAPublicKey otherKey = (RSAPublicKey) generator.generateKeyPair().getPublic();
        GoogleIdTokenVerifier verifierWithOtherKey = new GoogleIdTokenVerifier(
                NimbusJwtDecoder.withPublicKey(otherKey).build(), CLIENT_ID, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThatThrownBy(() -> verifierWithOtherKey.verify(idToken(c -> {})))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.AUTH_GOOGLE_FAILED);
    }

    private void assertFails(String idToken, ErrorCode expected) {
        assertThatThrownBy(() -> verifier().verify(idToken))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(expected);
    }

    private static GoogleIdTokenVerifier verifier() {
        return new GoogleIdTokenVerifier(
                NimbusJwtDecoder.withPublicKey(publicKey).build(), CLIENT_ID, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /** 기본은 올바른 Google id_token. customizer 로 한 가지씩 틀리게 바꾼다. */
    private static String idToken(Consumer<JwtClaimsSet.Builder> customizer) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer("https://accounts.google.com")
                .audience(List.of(CLIENT_ID))
                .subject("google-sub-1")
                .issuedAt(NOW.minusSeconds(10))
                .expiresAt(NOW.plus(Duration.ofHours(1)))
                .claim("email", "me@gmail.com")
                .claim("name", "박승수")
                .claim("email_verified", true);
        customizer.accept(claims);
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).build();
        return fakeGoogle.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }
}
