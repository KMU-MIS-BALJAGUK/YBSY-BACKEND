-- 고용노동부 공고 제2026-518호 (2026-12-25 확인), 원문 4쪽, 16쪽, 별첨2 21~22쪽.
-- 기존 확정·미확인 날짜 및 출처를 보존한다. 공고와 충돌하면 확인 전까지 UNVERIFIED로 전환한다.
-- 사용자 회차와 공용 회차의 ID를 보존한다.
-- 정보처리기사 2027년 정기 1회 필기
-- 정식명이 이미 존재하면 두 ID와 선택 이력을 보존한다.
UPDATE certificates SET round='2027년 정기 1회 필기', updated_at=CURRENT_TIMESTAMP
 WHERE owner_id IS NULL AND name='정보처리기사' AND round='2027년 정기 1회 필기 (예정)'
   AND NOT EXISTS (SELECT 1 FROM (SELECT id FROM certificates WHERE owner_id IS NULL AND name='정보처리기사' AND round='2027년 정기 1회 필기' LIMIT 1) existing_round);
UPDATE certificates SET apply_start='2027-01-18', apply_end='2027-01-21', exam_date='2027-02-12', exam_end_date='2027-03-02', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round IN ('2027년 정기 1회 필기', '2027년 정기 1회 필기 (예정)') AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round IN ('2027년 정기 1회 필기', '2027년 정기 1회 필기 (예정)') AND schedule_status='VERIFIED' AND (apply_start <> '2027-01-18' OR apply_end <> '2027-01-21' OR exam_date < '2027-02-12' OR exam_date > '2027-03-02' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리기사', '2027년 정기 1회 필기', '2027-01-18', '2027-01-21', '2027-02-12', '2027-03-02', 'UNVERIFIED', 6, 8, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리기사' AND round IN ('2027년 정기 1회 필기', '2027년 정기 1회 필기 (예정)'));

-- 정보처리기사 2027년 정기 1회 실기
UPDATE certificates SET apply_start='2027-03-22', apply_end='2027-03-25', exam_date='2027-04-17', exam_end_date='2027-05-04', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 1회 실기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 1회 실기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-03-22' OR apply_end <> '2027-03-25' OR exam_date < '2027-04-17' OR exam_date > '2027-05-04' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리기사', '2027년 정기 1회 실기', '2027-03-22', '2027-03-25', '2027-04-17', '2027-05-04', 'UNVERIFIED', 6, 8, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 1회 실기');

-- 정보처리기사 2027년 정기 2회 필기
UPDATE certificates SET apply_start='2027-04-12', apply_end='2027-04-15', exam_date='2027-05-07', exam_end_date='2027-05-26', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 필기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 필기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-04-12' OR apply_end <> '2027-04-15' OR exam_date < '2027-05-07' OR exam_date > '2027-05-26' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리기사', '2027년 정기 2회 필기', '2027-04-12', '2027-04-15', '2027-05-07', '2027-05-26', 'UNVERIFIED', 6, 8, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 필기');

-- 정보처리기사 2027년 정기 2회 실기
UPDATE certificates SET apply_start='2027-06-15', apply_end='2027-06-18', exam_date='2027-07-10', exam_end_date='2027-07-28', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 실기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 실기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-06-15' OR apply_end <> '2027-06-18' OR exam_date < '2027-07-10' OR exam_date > '2027-07-28' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리기사', '2027년 정기 2회 실기', '2027-06-15', '2027-06-18', '2027-07-10', '2027-07-28', 'UNVERIFIED', 6, 8, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 실기');

-- 정보처리기사 2027년 정기 3회 필기
UPDATE certificates SET apply_start='2027-07-20', apply_end='2027-07-23', exam_date='2027-08-13', exam_end_date='2027-09-01', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 필기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 필기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-07-20' OR apply_end <> '2027-07-23' OR exam_date < '2027-08-13' OR exam_date > '2027-09-01' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리기사', '2027년 정기 3회 필기', '2027-07-20', '2027-07-23', '2027-08-13', '2027-09-01', 'UNVERIFIED', 6, 8, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 필기');

-- 정보처리기사 2027년 정기 3회 실기
UPDATE certificates SET apply_start='2027-09-21', apply_end='2027-09-24', exam_date='2027-11-06', exam_end_date=NULL, schedule_status='VERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 실기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 실기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-09-21' OR apply_end <> '2027-09-24' OR exam_date < '2027-11-06' OR exam_date > '2027-11-06' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리기사', '2027년 정기 3회 실기', '2027-09-21', '2027-09-24', '2027-11-06', NULL, 'VERIFIED', 6, 8, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 실기');

-- 정보처리산업기사 2027년 정기 1회 필기
UPDATE certificates SET apply_start='2027-01-18', apply_end='2027-01-21', exam_date='2027-02-12', exam_end_date='2027-03-02', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 필기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 필기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-01-18' OR apply_end <> '2027-01-21' OR exam_date < '2027-02-12' OR exam_date > '2027-03-02' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리산업기사', '2027년 정기 1회 필기', '2027-01-18', '2027-01-21', '2027-02-12', '2027-03-02', 'UNVERIFIED', 5, 6, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 필기');

-- 정보처리산업기사 2027년 정기 1회 실기
UPDATE certificates SET apply_start='2027-03-22', apply_end='2027-03-25', exam_date='2027-04-17', exam_end_date='2027-05-04', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 실기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 실기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-03-22' OR apply_end <> '2027-03-25' OR exam_date < '2027-04-17' OR exam_date > '2027-05-04' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리산업기사', '2027년 정기 1회 실기', '2027-03-22', '2027-03-25', '2027-04-17', '2027-05-04', 'UNVERIFIED', 5, 6, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 실기');

-- 정보처리산업기사 2027년 정기 2회 필기
UPDATE certificates SET apply_start='2027-04-12', apply_end='2027-04-15', exam_date='2027-05-07', exam_end_date='2027-05-26', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 필기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 필기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-04-12' OR apply_end <> '2027-04-15' OR exam_date < '2027-05-07' OR exam_date > '2027-05-26' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리산업기사', '2027년 정기 2회 필기', '2027-04-12', '2027-04-15', '2027-05-07', '2027-05-26', 'UNVERIFIED', 5, 6, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 필기');

-- 정보처리산업기사 2027년 정기 2회 실기
UPDATE certificates SET apply_start='2027-06-15', apply_end='2027-06-18', exam_date='2027-07-10', exam_end_date='2027-07-28', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 실기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 실기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-06-15' OR apply_end <> '2027-06-18' OR exam_date < '2027-07-10' OR exam_date > '2027-07-28' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리산업기사', '2027년 정기 2회 실기', '2027-06-15', '2027-06-18', '2027-07-10', '2027-07-28', 'UNVERIFIED', 5, 6, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 실기');

-- 정보처리산업기사 2027년 정기 3회 필기
UPDATE certificates SET apply_start='2027-07-20', apply_end='2027-07-23', exam_date='2027-08-13', exam_end_date='2027-09-01', schedule_status='UNVERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 필기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 필기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-07-20' OR apply_end <> '2027-07-23' OR exam_date < '2027-08-13' OR exam_date > '2027-09-01' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리산업기사', '2027년 정기 3회 필기', '2027-07-20', '2027-07-23', '2027-08-13', '2027-09-01', 'UNVERIFIED', 5, 6, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 필기');

-- 정보처리산업기사 2027년 정기 3회 실기
UPDATE certificates SET apply_start='2027-09-21', apply_end='2027-09-24', exam_date='2027-11-06', exam_end_date=NULL, schedule_status='VERIFIED', source_url='https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 실기' AND schedule_status = 'ESTIMATED';
UPDATE certificates SET schedule_status='UNVERIFIED', updated_at=CURRENT_TIMESTAMP WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 실기' AND schedule_status='VERIFIED' AND (apply_start <> '2027-09-21' OR apply_end <> '2027-09-24' OR exam_date < '2027-11-06' OR exam_date > '2027-11-06' OR exam_end_date IS NOT NULL);
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, exam_end_date, schedule_status, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at)
SELECT '정보처리산업기사', '2027년 정기 3회 실기', '2027-09-21', '2027-09-24', '2027-11-06', NULL, 'VERIFIED', 5, 6, 'https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM certificates WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 실기');
