-- NULL은 기존 데이터처럼 입력 여부를 알 수 없는 날짜다.
ALTER TABLE certificates ADD COLUMN apply_start_inferred BOOLEAN NULL;
ALTER TABLE certificates ADD COLUMN apply_end_inferred BOOLEAN NULL;
