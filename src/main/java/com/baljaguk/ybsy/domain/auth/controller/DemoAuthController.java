package com.baljaguk.ybsy.domain.auth.controller;

import com.baljaguk.ybsy.domain.auth.dto.DemoLoginRequest;
import com.baljaguk.ybsy.domain.auth.dto.TokenResponse;
import com.baljaguk.ybsy.domain.auth.service.AuthService.LoginResult;
import com.baljaguk.ybsy.domain.auth.service.DemoAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 데모 로그인. {@code local}·{@code dev} 프로필에서만 존재한다 ({@link DemoAuthService} 참고).
 * AuthController 와 파일을 나눈 이유: 클래스 전체에 {@code @Profile} 을 붙여 운영에서는 이 경로가 통째로 사라지게 하려고.
 */
@Tag(name = "인증")
@RestController
@RequestMapping("/auth")
@Profile({"local", "dev"})
@RequiredArgsConstructor
public class DemoAuthController {

    private final DemoAuthService demoAuthService;
    private final RefreshTokenCookies refreshTokenCookies;

    @Operation(
            summary = "데모 로그인 (local·dev 전용)",
            description = """
                    Google 없이 @hakgi.test 데모 계정으로 로그인한다. 계정이 없으면 만든다.
                    응답은 Google 로그인과 같다(본문 Access JWT + Refresh 쿠키).
                    Swagger 에서 테스트할 때: 받은 accessToken 을 오른쪽 위 Authorize 에 붙여 넣는다.
                    운영 서버에는 이 API 가 없다(404).""")
    @PostMapping("/demo")
    public ResponseEntity<TokenResponse> loginAsDemo(@Valid @RequestBody DemoLoginRequest request) {
        LoginResult result = demoAuthService.login(request.email(), request.displayName());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookies.create(result.refreshToken()).toString())
                .body(TokenResponse.from(result.accessToken()));
    }
}
