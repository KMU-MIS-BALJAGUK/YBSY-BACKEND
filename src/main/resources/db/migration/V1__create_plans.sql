CREATE TABLE plans (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    title VARCHAR(30) NOT NULL,
    type VARCHAR(20) NOT NULL,
    credits INT NULL,
    load_level VARCHAR(20) NOT NULL,
    start_week INT NOT NULL,
    end_week INT NOT NULL,
    start_date DATE NULL,
    end_date DATE NULL,
    hours_per_week DECIMAL(4, 1) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    category_id BIGINT NULL,
    no_exam BOOLEAN NOT NULL DEFAULT FALSE,
    exam_only BOOLEAN NOT NULL DEFAULT FALSE,
    study_days JSON NULL,
    stopped_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_plans_user_semester_title UNIQUE (user_id, semester_id, title),
    CONSTRAINT ck_plans_title_length CHECK (CHAR_LENGTH(title) BETWEEN 1 AND 30),
    CONSTRAINT ck_plans_type CHECK (type IN ('CLASS', 'ACTIVITY', 'PROJECT', 'CATEGORY')),
    CONSTRAINT ck_plans_class_credits CHECK (
        (type = 'CLASS' AND credits BETWEEN 1 AND 12)
        OR (type <> 'CLASS' AND credits IS NULL)
    ),
    CONSTRAINT ck_plans_load_level CHECK (load_level IN ('LOW', 'NORMAL', 'HIGH', 'CUSTOM')),
    CONSTRAINT ck_plans_start_week CHECK (start_week BETWEEN 1 AND 16),
    CONSTRAINT ck_plans_end_week CHECK (end_week BETWEEN 1 AND 16),
    CONSTRAINT ck_plans_week_order CHECK (start_week <= end_week),
    CONSTRAINT ck_plans_date_pair CHECK (
        (start_date IS NULL AND end_date IS NULL)
        OR (start_date IS NOT NULL AND end_date IS NOT NULL AND start_date <= end_date)
    ),
    CONSTRAINT ck_plans_hours CHECK (
        hours_per_week BETWEEN 0.5 AND 60.0
        AND MOD(hours_per_week * 10, 5) = 0
    ),
    CONSTRAINT ck_plans_priority CHECK (priority IN ('IMPORTANT', 'NORMAL', 'LOW')),
    CONSTRAINT ck_plans_exam_options CHECK (
        type = 'CLASS' OR (no_exam = FALSE AND exam_only = FALSE)
    ),
    INDEX idx_plans_user_semester_week (user_id, semester_id, start_week)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- user_id, semester_id, and category_id are scalar references until their owning tables
-- and migrations are introduced. Add their foreign keys with the corresponding domain migration.
