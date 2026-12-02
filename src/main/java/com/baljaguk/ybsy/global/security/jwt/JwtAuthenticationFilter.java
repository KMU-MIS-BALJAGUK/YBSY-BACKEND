package com.baljaguk.ybsy.global.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청마다 {@code Authorization: Bearer <access JWT>} 를 읽어, 맞는 토큰이면 "이 요청은 N번 사용자"라고 기록한다.
 *
 * <p>토큰이 없거나 틀려도 여기서 바로 401 을 보내지 않고 그냥 다음으로 넘긴다.
 * 공개 경로(/auth/google 등)는 토큰 없이 통과해야 하고, 보호 경로는 뒤에서 Spring Security 가
 * "로그인 안 됨"으로 보고 {@code JsonAuthErrorHandler} 를 통해 401 을 보낸다. 401 을 만드는 곳을 한 군데로 모으려는 것이다.
 *
 * <p>{@code @Component} 를 붙이지 않는다. 붙이면 Spring Boot 가 이 필터를 서블릿 필터로도 따로 등록해서
 * 한 요청에 두 번 돈다. {@code SecurityConfig} 에서 직접 만들어 보안 필터 체인에만 넣는다.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtTokenProvider jwtTokenProvider;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            authenticate(token);
        }
        filterChain.doFilter(request, response);
    }

    /** "Bearer xxx" 에서 xxx 만 꺼낸다. 헤더가 없거나 다른 방식(Basic 등)이면 null. */
    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).strip();
        return token.isEmpty() ? null : token;
    }

    private void authenticate(String token) {
        try {
            Long userId = jwtTokenProvider.parseUserId(token);
            // principal(누구인가) = 사용자 id. 권한(ROLE) 구분이 없는 서비스라 권한 목록은 비워 둔다.
            var authentication = new UsernamePasswordAuthenticationToken(userId, null, List.of());
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
        } catch (JwtException e) {
            // 위조·만료·형식 오류. 로그인 안 된 요청으로 취급한다. 토큰 원문은 로그에 남기지 않는다.
            SecurityContextHolder.clearContext();
        }
    }
}
