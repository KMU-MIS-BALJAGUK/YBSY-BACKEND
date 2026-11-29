package com.baljaguk.ybsy.domain.auth.controller;

import com.baljaguk.ybsy.domain.auth.dto.GoogleLoginRequest;
import com.baljaguk.ybsy.domain.auth.dto.TokenResponse;
import com.baljaguk.ybsy.domain.auth.service.AuthService;
import com.baljaguk.ybsy.domain.auth.service.AuthService.LoginResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "Google 로그인 · 토큰 재발급 · 로그아웃")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenCookies refreshTokenCookies;

    @Operation(
            summary = "Google 로그인",
            description = """
                    프론트가 Google 콜백에서 받은 인가 코드와 PKCE code_verifier 를 보낸다.
                    처음 로그인하면 가입된다. 성공하면 본문에 Access JWT, Set-Cookie 로 Refresh 토큰(HttpOnly)을 준다.
                    프론트는 credentials: 'include' 로 호출해야 쿠키가 저장된다.""")
    @PostMapping("/google")
    public ResponseEntity<TokenResponse> loginWithGoogle(@Valid @RequestBody GoogleLoginRequest request) {
        LoginResult result = authService.loginWithGoogle(request.code(), request.codeVerifier(), request.redirectUri());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.create(result.refreshToken()).toString())
                .body(TokenResponse.from(result.accessToken()));
    }
}
