-- 국사편찬위원회 한국사능력검정시험 공식 공고(2026-11-03), 2026-12-25 확인.
-- https://www.historyexam.go.kr/pst/view.do?bbs=noti&pst_sno=1000030163
-- 정기 접수 전체 기간이며 실제 접수 가능 일시는 시·도별로 다를 수 있다.
-- 준비 4주·주당 5시간은 시행 기관이 아닌 서비스 기본값이다.
-- 불일치한 공용 확정 회차는 날짜를 보존하고 미확인으로 바꾼다. 개인 회차는 건드리지 않는다.

UPDATE certificates
SET schedule_status = 'UNVERIFIED', updated_at = CURRENT_TIMESTAMP
WHERE owner_id IS NULL
  AND name = '한국사능력검정시험 심화'
  AND schedule_status = 'VERIFIED'
  AND (
    (round = '제82회' AND (apply_start <> '2027-01-12' OR apply_end <> '2027-01-19' OR exam_date <> '2027-02-13' OR exam_end_date IS NOT NULL))
    OR (round = '제83회' AND (apply_start <> '2027-04-20' OR apply_end <> '2027-04-27' OR exam_date <> '2027-05-23' OR exam_end_date IS NOT NULL))
    OR (round = '제84회' AND (apply_start <> '2027-07-06' OR apply_end <> '2027-07-13' OR exam_date <> '2027-08-07' OR exam_end_date IS NOT NULL))
    OR (round = '제85회' AND (apply_start <> '2027-09-06' OR apply_end <> '2027-09-13' OR exam_date <> '2027-10-16' OR exam_end_date IS NOT NULL))
    OR (round = '제86회' AND (apply_start <> '2027-11-02' OR apply_end <> '2027-11-09' OR exam_date <> '2027-11-27' OR exam_end_date IS NOT NULL))
  );

INSERT INTO certificates
    (name, round, apply_start, apply_end, exam_date, prep_weeks, default_study_hours,
     source_url, owner_id, schedule_status, created_at, updated_at)
SELECT '한국사능력검정시험 심화', '제82회', '2027-01-12', '2027-01-19', '2027-02-13', 4, 5,
       'https://www.historyexam.go.kr/pst/view.do?bbs=noti&pst_sno=1000030163', NULL, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM certificates WHERE owner_id IS NULL
      AND name = '한국사능력검정시험 심화' AND round = '제82회'
);

INSERT INTO certificates
    (name, round, apply_start, apply_end, exam_date, prep_weeks, default_study_hours,
     source_url, owner_id, schedule_status, created_at, updated_at)
SELECT '한국사능력검정시험 심화', '제83회', '2027-04-20', '2027-04-27', '2027-05-23', 4, 5,
       'https://www.historyexam.go.kr/pst/view.do?bbs=noti&pst_sno=1000030163', NULL, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM certificates WHERE owner_id IS NULL
      AND name = '한국사능력검정시험 심화' AND round = '제83회'
);

INSERT INTO certificates
    (name, round, apply_start, apply_end, exam_date, prep_weeks, default_study_hours,
     source_url, owner_id, schedule_status, created_at, updated_at)
SELECT '한국사능력검정시험 심화', '제84회', '2027-07-06', '2027-07-13', '2027-08-07', 4, 5,
       'https://www.historyexam.go.kr/pst/view.do?bbs=noti&pst_sno=1000030163', NULL, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM certificates WHERE owner_id IS NULL
      AND name = '한국사능력검정시험 심화' AND round = '제84회'
);

INSERT INTO certificates
    (name, round, apply_start, apply_end, exam_date, prep_weeks, default_study_hours,
     source_url, owner_id, schedule_status, created_at, updated_at)
SELECT '한국사능력검정시험 심화', '제85회', '2027-09-06', '2027-09-13', '2027-10-16', 4, 5,
       'https://www.historyexam.go.kr/pst/view.do?bbs=noti&pst_sno=1000030163', NULL, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM certificates WHERE owner_id IS NULL
      AND name = '한국사능력검정시험 심화' AND round = '제85회'
);

INSERT INTO certificates
    (name, round, apply_start, apply_end, exam_date, prep_weeks, default_study_hours,
     source_url, owner_id, schedule_status, created_at, updated_at)
SELECT '한국사능력검정시험 심화', '제86회', '2027-11-02', '2027-11-09', '2027-11-27', 4, 5,
       'https://www.historyexam.go.kr/pst/view.do?bbs=noti&pst_sno=1000030163', NULL, 'VERIFIED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (
    SELECT 1 FROM certificates WHERE owner_id IS NULL
      AND name = '한국사능력검정시험 심화' AND round = '제86회'
);
