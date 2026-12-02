CREATE TABLE plan_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    name VARCHAR(10) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_plan_categories_user_name UNIQUE (user_id, name),
    CONSTRAINT ck_plan_categories_name_length CHECK (CHAR_LENGTH(name) BETWEEN 1 AND 10),
    INDEX idx_plan_categories_user_id_id (user_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE plans
    ADD CONSTRAINT fk_plans_category
        FOREIGN KEY (category_id) REFERENCES plan_categories (id)
        ON DELETE SET NULL;

-- The users table migration does not exist yet. Add the user_id foreign key with ON DELETE CASCADE
-- when the owning users table is introduced.
