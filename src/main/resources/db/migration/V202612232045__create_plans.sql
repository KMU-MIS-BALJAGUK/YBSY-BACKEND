-- #23. 학기별 30개 제한은 학기 행을 잠근 PlanService에서 검사한다.
CREATE TABLE plans (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    title VARCHAR(30) NOT NULL,
    type VARCHAR(16) NOT NULL,
    credits INT,
    load_level VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
    start_week INT NOT NULL,
    end_week INT NOT NULL,
    start_date DATE,
    end_date DATE,
    hours_per_week DECIMAL(3,1) NOT NULL,
    priority VARCHAR(16) NOT NULL,
    category_id BIGINT, -- plan_categories 생성 후 소유권 검사와 ON DELETE SET NULL 추가
    no_exam BOOLEAN NOT NULL DEFAULT FALSE,
    exam_only VARCHAR(16),
    study_days INT NOT NULL DEFAULT 0, -- 월요일부터 일요일까지 하위 7비트
    stopped_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_plans_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_plans_semester FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE CASCADE,
    CONSTRAINT uk_plans_title UNIQUE (user_id, semester_id, title),
    CONSTRAINT ck_plans_title CHECK (CHAR_LENGTH(TRIM(title)) BETWEEN 1 AND 30),
    CONSTRAINT ck_plans_type CHECK (type IN ('CLASS','ACTIVITY','PROJECT')),
    CONSTRAINT ck_plans_priority CHECK (priority IN ('HIGH','NORMAL','LOW')),
    CONSTRAINT ck_plans_load CHECK (load_level IN ('LOW','NORMAL','HIGH','CUSTOM')),
    CONSTRAINT ck_plans_weeks CHECK (start_week >= 1 AND end_week <= 16 AND start_week <= end_week),
    CONSTRAINT ck_plans_dates CHECK ((start_date IS NULL AND end_date IS NULL) OR
        (start_date IS NOT NULL AND end_date IS NOT NULL AND start_date <= end_date)),
    CONSTRAINT ck_plans_hours CHECK (hours_per_week BETWEEN 0.5 AND 60 AND MOD(hours_per_week * 10, 5) = 0),
    CONSTRAINT ck_plans_days CHECK (study_days BETWEEN 0 AND 127),
    CONSTRAINT ck_plans_class CHECK (
        (type = 'CLASS' AND credits IS NOT NULL AND credits BETWEEN 1 AND 12
         AND no_exam IN (TRUE, FALSE) AND (exam_only IS NULL OR (no_exam = FALSE AND exam_only IN ('MIDTERM','FINAL'))))
        OR (type <> 'CLASS' AND credits IS NULL AND no_exam = FALSE AND exam_only IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
