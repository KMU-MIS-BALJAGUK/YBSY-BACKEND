-- #52. 내 유형: 사용자가 직접 만드는 계획 유형 (B: 내 유형). 원본 public.plan_categories
-- 학기와 상관없이 같이 쓴다. 사용자당 10개 제한은 프로필 행을 잠근 CategoryService 에서 검사한다.
CREATE TABLE plan_categories (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    name       VARCHAR(10) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_plan_categories_name UNIQUE (user_id, name),
    CONSTRAINT fk_plan_categories_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_plan_categories_name CHECK (CHAR_LENGTH(TRIM(name)) BETWEEN 1 AND 10)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 유형을 지우면 그 계획은 지워지지 않고 "기타"(type = CUSTOM, category_id = NULL)로 남는다.
-- 원본은 (category_id, user_id) 복합 FK 로 "내 유형만"을 지켰다. MySQL 의 SET NULL 은 FK 칸을 모두 비우려 해서
-- NOT NULL 인 user_id 와 함께 쓸 수 없다. 그래서 소유권은 CategoryService 가 확인한다.
ALTER TABLE plans
    ADD CONSTRAINT fk_plans_category FOREIGN KEY (category_id) REFERENCES plan_categories (id) ON DELETE SET NULL;

ALTER TABLE plans DROP CONSTRAINT ck_plans_type;
ALTER TABLE plans ADD CONSTRAINT ck_plans_type CHECK (type IN ('CLASS', 'ACTIVITY', 'PROJECT', 'CUSTOM'));
