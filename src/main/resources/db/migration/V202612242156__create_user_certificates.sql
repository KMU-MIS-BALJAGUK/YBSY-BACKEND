CREATE TABLE user_certificates (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    certificate_id BIGINT NOT NULL,
    semester_id BIGINT NOT NULL,
    study_hours DECIMAL(4,2) NOT NULL,
    prep_weeks INT NOT NULL,
    notified_at DATETIME(6),
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_user_certificates_selection UNIQUE (user_id, certificate_id, semester_id),
    CONSTRAINT fk_user_certificates_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_certificates_certificate FOREIGN KEY (certificate_id) REFERENCES certificates(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_certificates_semester FOREIGN KEY (semester_id) REFERENCES semesters(id) ON DELETE CASCADE,
    CONSTRAINT ck_user_certificates_hours CHECK (study_hours BETWEEN 1 AND 40),
    CONSTRAINT ck_user_certificates_weeks CHECK (prep_weeks BETWEEN 1 AND 16),
    INDEX idx_user_certificates_semester (user_id, semester_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
