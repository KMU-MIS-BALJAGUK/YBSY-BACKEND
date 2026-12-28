-- #45. AI 추천 하루 사용 횟수 (B: AI). 원본 public.ai_usage
-- 원본 칸 이름 day·count 는 SQL 키워드와 겹쳐서 usage_date·used_count 로 바꿨다.
CREATE TABLE ai_usage (
    user_id    BIGINT NOT NULL,
    usage_date DATE   NOT NULL, -- 한국 날짜 (Asia/Seoul)
    used_count INT    NOT NULL,
    -- 사용자·날짜마다 한 줄. 이 키가 있어야 동시에 와도 같은 줄의 숫자를 올린다.
    PRIMARY KEY (user_id, usage_date),
    CONSTRAINT fk_ai_usage_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_ai_usage_count CHECK (used_count >= 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
