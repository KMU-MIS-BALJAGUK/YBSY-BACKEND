-- 사용자(로그인 계정)와 프로필 (A: 인증·프로필, 이슈 #1)
-- 원본: Supabase auth.users + public.profiles(handle_new_user 트리거로 자동 생성)
-- 이 서버에서는 가입 시 AuthService 가 users·profiles 를 한 트랜잭션에서 같이 만든다.

-- ── users: "누가 로그인했나" (인증 정보만) ─────────────────
CREATE TABLE users (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    -- Google 계정의 고유 번호(id_token 의 sub). 이메일은 바뀔 수 있어서 sub 로 사람을 찾는다.
    -- 데모 계정은 Google 로 로그인하지 않으므로 NULL. (UNIQUE 는 NULL 을 여러 개 허용)
    google_sub  VARCHAR(255) NULL,
    email       VARCHAR(320) NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_google_sub UNIQUE (google_sub),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ── profiles: "그 사람의 앱 정보" (1:1) ─────────────────────
-- 원본 profiles 의 학기 설정 칸(semester_start, available_hours, daily_hours, 시험 주차, study_style)은
-- semesters 와 중복이라 여기 두지 않는다 → B(semesters) 쪽으로. current_semester_id 는 semesters 테이블이
-- 생길 때 B 의 마이그레이션에서 ALTER TABLE 로 추가한다. (docs/MIGRATION.md 4장 "B와 함께 결정")
CREATE TABLE profiles (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    user_id            BIGINT      NOT NULL,
    -- 원본 CHECK(char_length <= 40). 길이는 VARCHAR(40) + DTO 검증으로 지킨다.
    display_name       VARCHAR(40) NULL,
    -- 개인정보 수집·이용 동의 시각. NULL = 미동의(온보딩 필요). 한 번 기록되면 바꾸지 않는다.
    privacy_agreed_at  DATETIME(6) NULL,
    created_at         DATETIME(6) NOT NULL,
    updated_at         DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_profiles_user_id UNIQUE (user_id),
    CONSTRAINT fk_profiles_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
