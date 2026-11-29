package com.baljaguk.ybsy.domain.auth.service;

import com.baljaguk.ybsy.domain.auth.google.GoogleIdTokenVerifier;
import com.baljaguk.ybsy.domain.auth.google.GoogleProperties;
import com.baljaguk.ybsy.domain.auth.google.GoogleTokenClient;
import com.baljaguk.ybsy.domain.auth.google.GoogleUser;
import com.baljaguk.ybsy.domain.auth.service.RefreshTokenService.IssuedRefreshToken;
import com.baljaguk.ybsy.domain.auth.service.RefreshTokenService.Rotated;
import com.baljaguk.ybsy.domain.user.entity.User;
import com.baljaguk.ybsy.domain.user.service.UserService;
import com.baljaguk.ybsy.global.error.BusinessException;
import com.baljaguk.ybsy.global.error.ErrorCode;
import com.baljaguk.ybsy.global.security.jwt.AccessToken;
import com.baljaguk.ybsy.global.security.jwt.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final GoogleProperties googleProperties;
    private final GoogleTokenClient googleTokenClient;
    private final GoogleIdTokenVerifier googleIdTokenVerifier;
    private final UserService userService;
    private final RefreshTokenService refreshTokenService;
    private final JwtTokenProvider jwtTokenProvider;

    /**
     * Google 로그인 (FR-01-1, FR-01-2, FR-01-6).
     *
     * <p>이 메서드에는 {@code @Transactional} 을 붙이지 않는다. Google 과 통신하는 동안(최대 수 초)
     * DB 연결을 붙잡고 있지 않으려고, DB 작업은 UserService·RefreshTokenService 의 짧은 트랜잭션에서 한다.
     */
    public LoginResult loginWithGoogle(String code, String codeVerifier, String redirectUri) {
        // 허용 목록에 없는 주소는 Google 에 보내기 전에 막는다 (NFR-SEC-4)
        if (!googleProperties.isAllowedRedirectUri(redirectUri)) {
            throw new BusinessException(ErrorCode.AUTH_REDIRECT_URI_NOT_ALLOWED);
        }

        String idToken = googleTokenClient.exchangeCode(code, codeVerifier, redirectUri);
        GoogleUser googleUser = googleIdTokenVerifier.verify(idToken);

        User user = userService.findOrCreateGoogleUser(googleUser.sub(), googleUser.email(), googleUser.name());
        return issueTokens(user);
    }

    /** 토큰 재발급 (FR-01-3). Refresh 토큰을 교체하고 새 Access 토큰을 준다. */
    public LoginResult refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_TOKEN_INVALID);
        }
        Rotated rotated = refreshTokenService.rotate(refreshToken);
        return new LoginResult(jwtTokenProvider.issue(rotated.userId()), rotated.next());
    }

    /**
     * 로그아웃 (FR-01-5). 이 기기의 Refresh 토큰만 지운다.
     * Access 토큰은 서버에 저장하지 않으므로 지울 수 없다. 남은 시간(최대 30분)이 지나면 저절로 만료되고,
     * 프론트는 로그아웃할 때 갖고 있던 Access 토큰을 버린다.
     */
    public void logout(String refreshToken) {
        if (refreshToken != null && !refreshToken.isBlank()) {
            refreshTokenService.delete(refreshToken);
        }
    }

    private LoginResult issueTokens(User user) {
        AccessToken accessToken = jwtTokenProvider.issue(user.getId());
        IssuedRefreshToken refreshToken = refreshTokenService.issue(user);
        return new LoginResult(accessToken, refreshToken);
    }

    public record LoginResult(AccessToken accessToken, IssuedRefreshToken refreshToken) {
    }
}
