package com.baljaguk.ybsy.domain.auth.service;

import com.baljaguk.ybsy.domain.auth.service.AuthService.LoginResult;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.service.UserService;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * 데모 로그인 (FR-01-7). Google 없이 데모 계정으로 토큰을 받는다.
 *
 * <p><b>{@code local}·{@code dev} 프로필에서만 빈이 만들어진다.</b> 운영(prod)·테스트 기본 설정에서는 이 클래스와
 * {@code DemoAuthController} 가 아예 없어서 {@code POST /auth/demo} 가 404 다. 비밀번호 없이 로그인되는 기능이라
 * 운영에 켜지면 안 된다 (원본도 Vercel Production 에서는 데모 로그인을 항상 껐다).
 */
@Service
@Profile({"local", "dev"})
@RequiredArgsConstructor
public class DemoAuthService {

    private final UserService userService;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenService refreshTokenService;

    public LoginResult login(String email, String displayName) {
        User user = userService.findOrCreateDemoUser(email, displayName);
        // Google 로그인과 같은 토큰을 준다. 그래서 프론트·Swagger 는 로그인 뒤의 흐름(재발급·로그아웃)을 똑같이 쓴다.
        return new LoginResult(jwtTokenProvider.issue(user.getId()), refreshTokenService.issue(user));
    }
}
