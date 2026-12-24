-- 원본 cf470d6 supabase/seed.sql의 공용 회차. 2027년 예정 일정은 확인 전 예상값이다.
-- 기존 UUID는 새 서버의 BIGINT ID로 자동 생성한다. 기존 사용자 선택 데이터는 포함하지 않는다.
INSERT INTO certificates (name, round, apply_start, apply_end, exam_date, prep_weeks, default_study_hours, source_url, owner_id, created_at, updated_at) VALUES
  ('정보처리기사', '2026년 정기 3회 필기', '2026-07-20', '2026-07-23', '2026-08-07', 6, 8, 'https://www.q-net.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('정보처리기사', '2026년 정기 3회 실기', '2026-09-21', '2026-09-28', '2026-10-24', 6, 8, 'https://www.q-net.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('정보처리기사', '2027년 정기 1회 필기 (예정)', '2027-01-11', '2027-01-14', '2027-01-29', 6, 8, 'https://www.q-net.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('정보처리산업기사', '2026년 정기 3회 필기', '2026-07-20', '2026-07-23', '2026-08-07', 5, 6, 'https://www.q-net.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('정보처리산업기사', '2026년 정기 3회 실기', '2026-09-21', '2026-09-28', '2026-10-24', 5, 6, 'https://www.q-net.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('SQLD', '제62회', '2026-07-20', '2026-07-24', '2026-08-22', 4, 6, 'https://www.dataq.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('SQLD', '제63회', '2026-10-12', '2026-10-16', '2026-11-14', 4, 6, 'https://www.dataq.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('ADsP', '제50회', '2026-07-06', '2026-07-10', '2026-08-08', 4, 6, 'https://www.dataq.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('ADsP', '제51회', '2026-09-28', '2026-10-02', '2026-10-31', 4, 6, 'https://www.dataq.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('빅데이터분석기사', '제13회 필기', '2026-08-03', '2026-08-07', '2026-09-05', 6, 8, 'https://www.dataq.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('빅데이터분석기사', '제13회 실기', '2026-10-26', '2026-10-30', '2026-11-28', 6, 8, 'https://www.dataq.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('한국사능력검정시험 심화', '제80회', '2026-09-15', '2026-09-22', '2026-10-17', 4, 5, 'https://www.historyexam.go.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('전산회계 1급', '제128회', '2026-08-27', '2026-09-02', '2026-10-03', 5, 6, 'https://license.kacpta.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('전산회계 1급', '제129회', '2026-11-05', '2026-11-11', '2026-12-05', 5, 6, 'https://license.kacpta.or.kr', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
  ('유통관리사 2급', '2026년 2회', '2026-07-30', '2026-08-05', '2026-08-22', 4, 5, 'https://license.korcham.net', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

-- Q-Net 기사·산업기사 2026년 제3회 공고는 시험 기간을 안내한다.
UPDATE certificates SET exam_end_date = '2026-09-01',
 source_url = 'https://www.q-net.or.kr/crf005.do?gId=&gSite=Q&id=crf00503s02&jmCd=2026&jmInfoDivCcd=C0'
 WHERE name IN ('정보처리기사', '정보처리산업기사') AND round = '2026년 정기 3회 필기';
UPDATE certificates SET exam_end_date = '2026-11-15',
 source_url = 'https://www.q-net.or.kr/crf005.do?gId=&gSite=Q&id=crf00503s02&jmCd=2026&jmInfoDivCcd=C0'
 WHERE name IN ('정보처리기사', '정보처리산업기사') AND round = '2026년 정기 3회 실기';

-- 공식 공고로 접수 기간과 단일 시험일을 확인한 회차만 VERIFIED로 표시한다.
UPDATE certificates SET schedule_status = 'VERIFIED',
 source_url = 'https://www.history.go.kr/download?id=000000035547'
 WHERE name = '한국사능력검정시험 심화' AND round = '제80회';
UPDATE certificates SET schedule_status = 'VERIFIED',
 source_url = 'https://license.korcham.net/co/examguide03.do?cd=0201&mm=31'
 WHERE name = '유통관리사 2급' AND round = '2026년 2회';
UPDATE certificates SET schedule_status = 'ESTIMATED'
 WHERE name = '정보처리기사' AND round = '2027년 정기 1회 필기 (예정)';
