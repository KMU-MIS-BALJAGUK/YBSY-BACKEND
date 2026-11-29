package com.baljaguk.ybsy.domain.user.entity;

import com.baljaguk.ybsy.global.common.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사용자의 앱 정보 (테이블 profiles). {@link User} 와 1:1 이다.
 * 원본은 handle_new_user 트리거가 가입 때 자동으로 만들었고, 이 서버에서는 가입 처리에서 User 와 함께 만든다.
 */
@Entity
@Table(name = "profiles")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Profile extends BaseTimeEntity {

    /** 원본 CHECK(char_length(display_name) <= 40). */
    public static final int DISPLAY_NAME_MAX_LENGTH = 40;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(length = DISPLAY_NAME_MAX_LENGTH)
    private String displayName;

    /** 개인정보 수집·이용 동의 시각. null 이면 아직 동의 안 함(온보딩 필요). */
    private Instant privacyAgreedAt;

    /**
     * 지금 보고 있는 학기 id (semesters.id). 가입 직후 첫 학기가 만들어지기 전까지만 null.
     * Semester 엔티티 대신 id 로 둔다. user 도메인이 semester 도메인의 엔티티에 의존하지 않게 하려는 것이다.
     * 학기가 지워지면 DB 가 null 로 바꾼다(FK ON DELETE SET NULL).
     */
    private Long currentSemesterId;

    private Profile(User user) {
        this.user = user;
    }

    /** 가입할 때 빈 프로필을 만든다. 이름·동의는 온보딩에서 채운다. */
    public static Profile createFor(User user) {
        return new Profile(user);
    }

    /** 표시 이름 변경. 빈 문자열은 "이름 없음"(null)으로 본다. */
    public void changeDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            this.displayName = null;
            return;
        }
        String trimmed = displayName.strip();
        if (trimmed.length() > DISPLAY_NAME_MAX_LENGTH) {
            throw new IllegalArgumentException("표시 이름은 " + DISPLAY_NAME_MAX_LENGTH + "자 이하여야 한다");
        }
        this.displayName = trimmed;
    }

    /** 개인정보 동의 기록. 처음 동의한 시각만 남기고, 다시 불러도 바꾸지 않는다. */
    public void agreePrivacy(Instant now) {
        if (this.privacyAgreedAt == null) {
            this.privacyAgreedAt = now;
        }
    }

    public boolean hasAgreedPrivacy() {
        return privacyAgreedAt != null;
    }

    /**
     * 지금 보고 있는 학기를 바꾼다. 가입 때 첫 학기 지정, 학기 전환·다음 학기 시작 때 쓴다.
     * 그 학기가 이 사용자의 것인지는 부르는 쪽(SemesterService 등)이 확인한다.
     */
    public void changeCurrentSemester(Long semesterId) {
        if (semesterId == null) {
            throw new IllegalArgumentException("현재 학기 id 가 없습니다");
        }
        this.currentSemesterId = semesterId;
    }
}
