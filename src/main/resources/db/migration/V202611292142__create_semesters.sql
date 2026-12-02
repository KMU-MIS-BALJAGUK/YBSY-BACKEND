-- 학기와 학기 설정 (B: 학기, 원본 create_first_semester / FR-01-6)
-- 원본: public.semesters + profiles 의 학기 설정 칸(semester_start, daily_hours, 시험 주차, study_style)
--
-- 결정 (PR #5 리뷰에서 합의)
-- - 학기 설정은 semesters 에만 둔다. 원본은 profiles 와 semesters 에 같은 값이 있어서 sync_current_semester
--   트리거로 맞췄는데, 한 곳에만 두면 동기화할 일 자체가 없다.
-- - profiles 에는 "지금 보고 있는 학기"를 가리키는 current_semester_id 만 둔다. profiles 는 A 테이블이지만
--   semesters 가 있어야 FK 를 걸 수 있어서 semesters 를 만드는 이 마이그레이션에서 추가한다.

-- ── semesters: 사용자의 학기 하나 = 행 하나 ────────────────
CREATE TABLE semesters (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    user_id         BIGINT      NOT NULL,
    -- 개강일. 첫 학기는 가입 직후 만들어지고 개강일은 온보딩에서 받으므로 그 전까지 NULL.
    semester_start  DATE        NULL,
    -- 중간·기말고사 주차. 대부분의 학교가 8·15주차라 원본 기본값을 그대로 쓴다.
    midterm_week    TINYINT     NOT NULL DEFAULT 8,
    final_week      TINYINT     NOT NULL DEFAULT 15,
    -- 공부 성향 (StudyStyle enum 이름: STEADY, NORMAL, CRAM). JSON 으로는 소문자(steady·normal·cram)로 주고받는다.
    -- 원본처럼 NOT NULL + 기본값 꾸준형(text not null default 'steady' + CHECK 세 값). 온보딩 전에도 꾸준형으로 계산된다.
    study_style     VARCHAR(20) NOT NULL DEFAULT 'STEADY',
    -- 요일별로 쓸 수 있는 시간. 원본 daily_hours smallint[7] 을 컬럼 7개로 바꿨다.
    --   MySQL 에는 배열 타입이 없다. JSON 컬럼은 CHECK·타입 검사가 약하고, 별도 테이블은 늘 7행 고정이라 과하다.
    --   요일은 7개로 고정이므로 컬럼으로 두면 요일마다 0~24 CHECK 를 걸 수 있다.
    -- 한 주 합계(원본 available_hours)는 저장하지 않고 이 7개로 계산한다. 저장하면 합계와 요일 값이 어긋날 수 있다.
    -- NULL = 아직 입력 안 함(온보딩 전).
    mon_hours       TINYINT     NULL,
    tue_hours       TINYINT     NULL,
    wed_hours       TINYINT     NULL,
    thu_hours       TINYINT     NULL,
    fri_hours       TINYINT     NULL,
    sat_hours       TINYINT     NULL,
    sun_hours       TINYINT     NULL,
    created_at      DATETIME(6) NOT NULL,
    updated_at      DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    -- 사용자 탈퇴(users 삭제) 시 학기도 같이 지운다 (FR-09-2).
    CONSTRAINT fk_semesters_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    -- 한 학기는 16주. 기말이 중간보다 뒤여야 한다.
    CONSTRAINT chk_semesters_exam_weeks CHECK (
        midterm_week BETWEEN 1 AND 16
        AND final_week BETWEEN 1 AND 16
        AND midterm_week < final_week
    ),
    -- 공부 성향은 세 값만 (원본 profiles_study_style_check).
    CONSTRAINT chk_semesters_study_style CHECK (study_style IN ('STEADY', 'NORMAL', 'CRAM')),
    -- 하루는 24시간. NULL(미입력)은 허용.
    CONSTRAINT chk_semesters_daily_hours CHECK (
        (mon_hours IS NULL OR mon_hours BETWEEN 0 AND 24)
        AND (tue_hours IS NULL OR tue_hours BETWEEN 0 AND 24)
        AND (wed_hours IS NULL OR wed_hours BETWEEN 0 AND 24)
        AND (thu_hours IS NULL OR thu_hours BETWEEN 0 AND 24)
        AND (fri_hours IS NULL OR fri_hours BETWEEN 0 AND 24)
        AND (sat_hours IS NULL OR sat_hours BETWEEN 0 AND 24)
        AND (sun_hours IS NULL OR sun_hours BETWEEN 0 AND 24)
    ),
    -- "내 학기 목록"은 항상 user_id 로 찾는다.
    -- (FK 를 걸면 InnoDB 가 인덱스를 자동으로 만들지만, 의도를 드러내려고 이름을 붙여 직접 둔다.)
    INDEX idx_semesters_user_id (user_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- ── profiles.current_semester_id: 지금 보고 있는 학기 ─────
-- NULL 허용: 가입 트랜잭션 안에서 profiles 를 먼저 만들고 학기를 만든 뒤 채우기 때문.
-- ON DELETE SET NULL: 학기가 지워져도(예: 학기 전환 때 빈 학기 삭제) 프로필은 남기고 가리키는 값만 비운다.
--   CASCADE 로 두면 학기 하나 지울 때 프로필이 같이 사라진다.
-- ADD COLUMN 과 ADD CONSTRAINT 를 두 문장으로 나눈 이유: 테스트용 H2 가 ALTER 한 문장의 여러 절을 읽지 못한다.
ALTER TABLE profiles ADD COLUMN current_semester_id BIGINT NULL;
ALTER TABLE profiles ADD CONSTRAINT fk_profiles_current_semester
    FOREIGN KEY (current_semester_id) REFERENCES semesters (id) ON DELETE SET NULL;
