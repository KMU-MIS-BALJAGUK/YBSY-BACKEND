package com.baljaguk.ybsy.domain.auth.google;

/**
 * 검증을 마친 id_token 에서 꺼낸 사용자 정보.
 *
 * @param sub   Google 계정 고유 번호. 이메일이 바뀌어도 그대로다
 * @param email 인증된 이메일 (email_verified = true 확인 후에만 만든다)
 * @param name  Google 프로필 이름 (scope 에 profile 이 있을 때). 없을 수 있다
 */
public record GoogleUser(String sub, String email, String name) {
}
