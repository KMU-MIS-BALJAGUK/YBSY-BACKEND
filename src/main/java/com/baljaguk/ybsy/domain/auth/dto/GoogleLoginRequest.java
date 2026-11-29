package com.baljaguk.ybsy.domain.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 프론트가 Google 콜백에서 받은 값을 그대로 넘긴다. */
public record GoogleLoginRequest(
        @Schema(description = "Google 이 콜백으로 준 인가 코드")
        @NotBlank @Size(max = 2048)
        String code,

        @Schema(description = "PKCE code_verifier (프론트가 인가 요청 전에 만든 값)")
        @NotBlank @Size(min = 43, max = 128) // RFC 7636 4.1
        String codeVerifier,

        @Schema(description = "인가 요청에 쓴 redirect_uri", example = "http://localhost:5173/auth/callback")
        @NotBlank @Size(max = 2048)
        String redirectUri
) {
}
