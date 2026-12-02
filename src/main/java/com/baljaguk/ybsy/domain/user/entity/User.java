package com.baljaguk.ybsy.domain.user.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 로그인 계정 (테이블 users). 인증에 필요한 정보만 둔다. 앱 정보는 {@link Profile}.
 */
@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA 가 DB 에서 읽어 올 때만 쓰는 생성자. 밖에서 빈 User 를 못 만들게 막는다.
public class User extends BaseTimeEntity {

    /** 데모 계정 이메일 도메인 (원본 hook_google_only_signup 의 예외). */
    private static final String DEMO_EMAIL_DOMAIN = "@hakgi.test";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // AUTO_INCREMENT 를 DB 가 채운다
    private Long id;

    /** Google id_token 의 sub. 데모 계정은 null. */
    @Column(unique = true)
    private String googleSub;

    @Column(nullable = false, unique = true, length = 320)
    private String email;

    private User(String googleSub, String email) {
        this.googleSub = googleSub;
        this.email = email;
    }

    /** Google 로그인으로 처음 들어온 사용자. */
    public static User ofGoogle(String googleSub, String email) {
        return new User(googleSub, email);
    }

    /** 데모 로그인 사용자 (local·dev 전용, FR-01-7). */
    public static User ofDemo(String email) {
        if (!email.endsWith(DEMO_EMAIL_DOMAIN)) {
            throw new IllegalArgumentException("데모 계정은 " + DEMO_EMAIL_DOMAIN + " 이메일만 쓸 수 있다");
        }
        return new User(null, email);
    }

    /** 데모 계정은 회원 탈퇴·학기 초기화가 막혀 있다 (원본 delete_my_account 등). */
    public boolean isDemo() {
        return email.endsWith(DEMO_EMAIL_DOMAIN);
    }

    /** Google 쪽에서 이메일이 바뀌었으면 로그인할 때 맞춰 준다. */
    public void updateEmail(String email) {
        this.email = email;
    }
}
