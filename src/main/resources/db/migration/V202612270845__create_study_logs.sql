-- 실제로 공부한 시간 (#43). 원본 study_logs. 계획 또는 자격증 하나의 하루치가 한 줄이다.
CREATE TABLE study_logs (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    plan_id BIGINT,
    certificate_id BIGINT,
    study_date DATE NOT NULL,
    hours DECIMAL(4,2) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    -- 원본은 UNIQUE NULLS NOT DISTINCT 하나였다. MySQL 은 NULL 끼리를 다른 값으로 보므로 대상별로 나눈다.
    CONSTRAINT uk_study_logs_plan UNIQUE (semester_id, plan_id, study_date),
    CONSTRAINT uk_study_logs_certificate UNIQUE (semester_id, certificate_id, study_date),
    CONSTRAINT fk_study_logs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_study_logs_semester FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE CASCADE,
    CONSTRAINT fk_study_logs_plan FOREIGN KEY (plan_id) REFERENCES plans(id) ON DELETE CASCADE,
    -- 자격증 선택(user_certificates)이 아니라 회차를 가리킨다. 선택을 해제해도 기록은 남는다.
    CONSTRAINT fk_study_logs_certificate FOREIGN KEY (certificate_id) REFERENCES certificates(id) ON DELETE CASCADE,
    CONSTRAINT ck_study_logs_one_target CHECK (
        (plan_id IS NOT NULL AND certificate_id IS NULL) OR (plan_id IS NULL AND certificate_id IS NOT NULL)),
    CONSTRAINT ck_study_logs_hours CHECK (hours BETWEEN 0 AND 24),
    INDEX idx_study_logs_date (user_id, semester_id, study_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
