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
import org.springframework.web.bind.annotation.CookieValue;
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

    @Operation(
            summary = "토큰 재발급",
            description = """
                    Refresh 쿠키로 새 Access JWT 를 받는다. Refresh 토큰도 새것으로 바뀐다(Set-Cookie).
                    Access 토큰이 만료돼 401 을 받으면 이것을 한 번 부르고, 여기서도 401 이면 로그인 화면으로 보낸다.
                    본문은 보내지 않는다. credentials: 'include' 로 호출해야 쿠키가 실린다.""")
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @CookieValue(name = RefreshTokenCookies.NAME, required = false) String refreshToken) {
        LoginResult result = authService.refresh(refreshToken);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.create(result.refreshToken()).toString())
                .body(TokenResponse.from(result.accessToken()));
    }

    @Operation(
            summary = "로그아웃",
            description = "이 기기의 Refresh 토큰을 지우고 쿠키를 삭제한다. 이미 로그아웃된 상태여도 204 다.")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookies.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.expire().toString())
                .build();
    }
}
