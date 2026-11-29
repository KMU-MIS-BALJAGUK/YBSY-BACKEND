package com.baljaguk.ybsy.domain.auth.google;

/**
 * Google 토큰 엔드포인트에서 인가 코드를 id_token 으로 바꾼다.
 *
 * <p>인터페이스로 둔 이유: 테스트에서 실제 Google 을 부르지 않고 가짜로 바꾸기 위해서다 (테스트 가이드 규칙).
 */
public interface GoogleTokenClient {

    /**
     * @return Google 이 준 id_token (아직 검증 전인 JWT 문자열)
     * @throws com.baljaguk.ybsy.global.error.BusinessException
     *         AUTH_GOOGLE_FAILED(코드가 틀림·만료·재사용), AUTH_GOOGLE_UNAVAILABLE(Google 과 통신 실패)
     */
    String exchangeCode(String code, String codeVerifier, String redirectUri);
}
