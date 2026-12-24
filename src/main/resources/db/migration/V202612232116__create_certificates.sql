-- 회차 목록은 계정 단위로 공유한다. 학기별 선택은 user_certificates에서 관리한다.
CREATE TABLE certificates (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    round VARCHAR(100) NOT NULL,
    apply_start DATE NOT NULL,
    apply_end DATE NOT NULL,
    exam_date DATE NOT NULL,
    schedule_status VARCHAR(16) NOT NULL DEFAULT 'UNVERIFIED',
    exam_end_date DATE, -- NULL이면 단일 시험일, 값이 있으면 exam_date부터 이 날짜까지 시험 기간
    prep_weeks INT NOT NULL,
    default_study_hours DECIMAL(4,1) NOT NULL,
    source_url VARCHAR(2048),
    owner_id BIGINT,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    -- UNIQUE는 NULL을 여러 번 허용하므로 공용 회차에만 별도의 고정 키를 부여한다.
    public_key INT GENERATED ALWAYS AS (CASE WHEN owner_id IS NULL THEN 1 ELSE NULL END),
    CONSTRAINT uk_certificates_public UNIQUE (public_key, name, round),
    CONSTRAINT uk_certificates_owner UNIQUE (owner_id, name, round),
    CONSTRAINT fk_certificates_owner FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT ck_certificates_name CHECK (CHAR_LENGTH(TRIM(name)) > 0),
    CONSTRAINT ck_certificates_round CHECK (CHAR_LENGTH(TRIM(round)) > 0),
    CONSTRAINT ck_certificates_dates CHECK (apply_start <= apply_end AND apply_end < exam_date),
    CONSTRAINT ck_certificates_exam_period CHECK (exam_end_date IS NULL OR exam_date <= exam_end_date),
    CONSTRAINT ck_certificates_schedule_status CHECK (schedule_status IN ('VERIFIED', 'UNVERIFIED', 'ESTIMATED')),
    CONSTRAINT ck_certificates_weeks CHECK (prep_weeks BETWEEN 1 AND 16),
    CONSTRAINT ck_certificates_hours CHECK (default_study_hours BETWEEN 1 AND 40)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
