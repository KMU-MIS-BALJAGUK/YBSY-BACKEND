-- 요일별 시간: "모두 비었거나, 모두 채워져 있고 한 주 합계 1시간 이상" (B: 학기 설정, 이슈 #18)
--
-- 원본은 한 주 합계를 available_hours 칸에 두고 CHECK (available_hours BETWEEN 1 AND 168) 로 지켰다.
-- 이 서버는 합계를 저장하지 않고 요일별 7칸에서 계산하므로(V202611292142 참고), 같은 규칙을 7칸에 직접 건다.
-- - 7칸이 모두 NULL: 아직 학기 설정 전(가입 직후 첫 학기, 다음 학기 시작 직후)
-- - 7칸이 모두 값: 학기 설정 완료. 합계는 1 이상 (하루 최대 24라 합계 최대 168 은 기존 CHECK 로 이미 지켜진다)
-- - 일부만 NULL 인 상태는 허용하지 않는다. 화면은 항상 7칸을 한꺼번에 저장한다.
--
-- V202611292142 는 이미 main 에 머지돼서 고치지 않고 새 파일로 추가한다 (db/migration/README.md).
ALTER TABLE semesters ADD CONSTRAINT chk_semesters_daily_hours_total CHECK (
    (mon_hours IS NULL AND tue_hours IS NULL AND wed_hours IS NULL AND thu_hours IS NULL
        AND fri_hours IS NULL AND sat_hours IS NULL AND sun_hours IS NULL)
    OR
    (mon_hours IS NOT NULL AND tue_hours IS NOT NULL AND wed_hours IS NOT NULL AND thu_hours IS NOT NULL
        AND fri_hours IS NOT NULL AND sat_hours IS NOT NULL AND sun_hours IS NOT NULL
        AND mon_hours + tue_hours + wed_hours + thu_hours + fri_hours + sat_hours + sun_hours >= 1)
);
