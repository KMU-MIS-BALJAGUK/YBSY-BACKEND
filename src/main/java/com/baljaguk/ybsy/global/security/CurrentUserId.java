package com.baljaguk.ybsy.global.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * 컨트롤러 파라미터에 붙이면 현재 로그인한 사용자 id 를 넣어 준다.
 *
 * <pre>{@code
 * @GetMapping("/me")
 * public ProfileResponse me(@CurrentUserId Long userId) { ... }
 * }</pre>
 *
 * JWT 필터가 principal 에 넣어 둔 사용자 id 를 꺼내는 {@link AuthenticationPrincipal} 의 별칭이다.
 * 사용자 id 는 항상 토큰에서만 가져온다. 경로·쿼리·본문으로 받지 않는다 (남의 id 를 넣는 요청을 막는다).
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal
public @interface CurrentUserId {
}
