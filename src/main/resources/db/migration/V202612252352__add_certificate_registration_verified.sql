-- 접수 기간만 따로 확인된 공용 회차를 표시한다.
-- VERIFIED는 시험일과 접수 기간을 모두 확인한 기존 상태이므로 응답에서 접수 확인으로 해석한다.
ALTER TABLE certificates ADD COLUMN registration_verified BOOLEAN NOT NULL DEFAULT FALSE;
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리기사' AND round IN ('2027년 정기 1회 필기', '2027년 정기 1회 필기 (예정)') AND apply_start='2027-01-18' AND apply_end='2027-01-21';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 1회 실기' AND apply_start='2027-03-22' AND apply_end='2027-03-25';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 필기' AND apply_start='2027-04-12' AND apply_end='2027-04-15';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 2회 실기' AND apply_start='2027-06-15' AND apply_end='2027-06-18';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 필기' AND apply_start='2027-07-20' AND apply_end='2027-07-23';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 필기' AND apply_start='2027-01-18' AND apply_end='2027-01-21';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 1회 실기' AND apply_start='2027-03-22' AND apply_end='2027-03-25';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 필기' AND apply_start='2027-04-12' AND apply_end='2027-04-15';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 2회 실기' AND apply_start='2027-06-15' AND apply_end='2027-06-18';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 필기' AND apply_start='2027-07-20' AND apply_end='2027-07-23';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리기사' AND round = '2027년 정기 3회 실기' AND apply_start='2027-09-21' AND apply_end='2027-09-24';
UPDATE certificates SET registration_verified = TRUE WHERE owner_id IS NULL AND name='정보처리산업기사' AND round = '2027년 정기 3회 실기' AND apply_start='2027-09-21' AND apply_end='2027-09-24';
