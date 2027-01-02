# Supabase → Spring Boot + MySQL 이전 대응표

원본: 학기예보 1차 서비스(React + Supabase). 기준: 요구사항 명세서 'API·DB 함수', 'DB 테이블', '기능 명세' 시트.
상태: ⬜ 시작 전 · 🟨 진행 중 · ✅ 완료. 작업 PR에서 이 문서를 같이 갱신한다.

## 1. 결정 사항

| 항목 | 원본 | 이전 후 | 비고 |
|---|---|---|---|
| DB | Supabase PostgreSQL | MySQL 8 | 스키마는 Flyway로 다시 작성 |
| 마이그레이션 버전 | `supabase/migrations/2026…_*.sql` | Flyway `V{yyyyMMddHHmm}__*.sql` (날짜·시간) | 동시 작업 시 번호 충돌 방지. `db/migration/README.md` |
| 인증 | Supabase Auth (Google, PKCE) | Google OAuth2 직접 구현 + 자체 JWT | 3장 |
| 권한 | RLS (본인 행만) | Service에서 현재 사용자 id 조건 | 남의 데이터 → 404 |
| SQL 함수·트리거 | DB 안 | Service + `@Transactional` | 4장 |
| AI 추천 | Edge Function `estimate-hours` | Spring Service (Claude API) | 키는 서버 환경변수 |
| 부담 계산 | 프론트 `calc.ts` | **프론트 유지** | 서버는 데이터 API만. `GET /forecast`는 추후 토론 |
| 응답 형식 | supabase-js | 성공: DTO 그대로 / 실패: `ErrorResponse{code,message,fieldErrors}` | |

## 2. 도메인 담당과 API

명세서 'API·DB 함수' 시트의 색 묶음 기준.

### A. 인증 · 프로필

| 기능 | 원본 | API | 서버 규칙 | 명세 | 상태 |
|---|---|---|---|---|---|
| Google 로그인 | `supabase.auth.signInWithOAuth` | `POST /auth/google` | 인가 코드 교환, id_token 검증, 첫 로그인이면 사용자·프로필·첫 학기 생성 후 현재 학기로 지정 (`AuthService`·`UserService` → B `SemesterService.createFirstSemester`, 한 트랜잭션) | FR-01-1, FR-01-6 | ✅ |
| 토큰 재발급 (세션 유지) | supabase-js 자동 갱신 | `POST /auth/refresh` *(추가)* | Refresh 토큰(HttpOnly 쿠키) 교체 발급, 폐기된 토큰 재사용 시 그 사용자 토큰 전부 폐기 (`RefreshTokenService.rotate`) | FR-01-3 | ✅ |
| 로그아웃 | `supabase.auth.signOut` | `POST /auth/logout` | 이 기기의 Refresh 토큰 삭제 + 쿠키 삭제 (`RefreshTokenService.delete`) | FR-01-5 | ✅ |
| 가입 제한 | `hook_google_only_signup` | (로그인 API 안) | Google 계정만. 데모(@hakgi.test)는 아래 데모 로그인으로 (가입 경로가 `/auth/google` 뿐이라 자동으로 지켜짐) | FR-01-2 | ✅ |
| 데모 로그인 | `VITE_DEMO_LOGIN` + 비밀번호 로그인 | `POST /auth/demo` *(추가)* | `local`·`dev` 프로필에서만 빈 생성(`@Profile`), 그 외 404. `@hakgi.test` 만, 없으면 생성 (`DemoAuthService`) | FR-01-7 | ✅ |
| 내 정보 조회 | `from('profiles').select` | `GET /me` | `UserService.getMe`. 온보딩 완료 여부(`onboardingCompleted`, 원본 `isOnboardingDone`) 포함 | | ✅ |
| 내 정보·학기 설정 수정 | `from('profiles').update` + 트리거 | `PATCH /me` | 이름·동의만 (`UserService.updateMe`). 동의 시각은 처음 한 번만 서버 시각으로 기록. 학기 설정은 B `PUT /semesters/current` 로 분리 (#18) | FR-02-3~5, FR-09-1 | ✅ |
| 회원 탈퇴 | `rpc('delete_my_account')` | `DELETE /me` | 데모 계정 차단(`USER_DEMO_ACCOUNT_CANNOT_DELETE`, 원본 P0040), 모든 데이터 CASCADE 삭제 (`UserService.deleteMe`) | FR-09-2 | ✅ |

### B. 학기 · 내 유형 · 기록 · AI

| 기능 | 원본 | API | 서버 규칙 | 상태 |
|---|---|---|---|---|
| 학기 목록 | `from('semesters').select` | `GET /semesters` | 개강일 순, 설정 중인 학기는 맨 뒤, 지금 학기에 `current` (`SemesterService.getMySemesters`) | 🟨 |
| 학기 설정 수정 | `from('profiles').update` + `sync_current_semester` | `PUT /semesters/current` *(B 로 분리)* | 지금 학기 설정 전체 저장. 개강일 변경 시 날짜 기반 계획 주차도 같은 트랜잭션에서 재계산 | 🟨 |
| 학기 전환 | `rpc('switch_semester')` | `POST /semesters/{id}/switch` | 빈 학기는 떠날 때 삭제, 남의 학기 404 `SEMESTER_NOT_FOUND`(원본 P0041) (`SemesterService.switchSemester`). 개강일·계획·고른 자격증·기록이 모두 없을 때만 삭제 | 🟨 |
| 다음 학기 시작 | `rpc('start_next_semester')` | `POST /semesters` | 시험 주차·공부 성향·요일별 시간 이어 씀, 개강일만 비움. 새 학기를 지금 학기로, 떠나는 빈 학기는 삭제(전환과 같은 규칙) (`SemesterService.startNextSemester`) | 🟨 |
| 이번 학기 초기화 | `rpc('reset_current_semester')` | `POST /semesters/current/reset` | 데모 계정 차단 | ⬜ |
| 학기 파일 불러오기 | 화면에서 여러 번 insert | `POST /semesters/current/import` | `SemesterImportService` 한 트랜잭션. 파일은 원본 형식(v1) 그대로 받음. `custom`은 내 유형 전까지 `activity`. 원본과 달리 제목이 겹치면 전체 거절 | 🟨 |
| 내 유형 목록·추가·삭제 | `from('plan_categories')` | `GET/POST /categories`, `DELETE /categories/{id}` | 10개 제한, 이름 1~10자, 삭제하면 계획은 "기타"로 (#52) | 🟨 |
| 기록 목록 | `from('study_logs').select` | `GET /logs?from=&to=` | 본인·지금 학기만, 날짜순. `from`·`to`는 각각 생략 가능, 둘 다 없으면 학기 전체 (`StudyLogService.list`) (#43) | 🟨 |
| 기록 저장 | 있으면 update, 없으면 insert | `PUT /logs` | 같은 날 같은 일은 한 줄. 학기 행을 잠그고 조회 후 저장 (`StudyLogService.save`). 계획은 본인·지금 학기 것, 자격증은 공용·본인 것만 (#43) | 🟨 |
| 기록 삭제 | `from('study_logs').delete` | `DELETE /logs/{id}` | 본인·지금 학기만, 그 외 404 (#43) | 🟨 |
| AI 추천 | Edge Function `estimate-hours` | `POST /ai/estimate` | kind 4종 중 `plan`·`available` 구현(#45), `timetable`은 아래 `/ai/timetable`로 분리, `onboarding`은 후속(#48). 저장 안 함, 프롬프트 인젝션 가드. 요일별 시간은 배열 대신 `monHours`~`sunHours`. 계획 유형은 `custom`("기타 일정")까지 네 가지(#52) | 🟨 |
| AI 시간표 읽기 | Edge Function `estimate-hours` (`timetable`) | `POST /ai/timetable` | 글 4,000자·캡처(base64 약 3MB) 중 하나 이상. 수업 15개까지, 이름 중복 제거, 저장 안 함. 원본과 달리 이미지 형식이 틀리면 글이 있어도 400 (`AiTimetableService`) (#47) | 🟨 |
| AI 횟수 차감 | `rpc('consume_ai_quota')` | (모든 `/ai/*` 안) | 하루 20회(한국 날짜), UPSERT +1, 429 `AI_QUOTA_EXCEEDED` | 🟨 |

### C. 온보딩 · 계획 · 자격증

| 기능 | 원본 | API | 서버 규칙 | 상태 |
|---|---|---|---|---|
| 온보딩 계획·자격증 저장 | `rpc('save_onboarding_plans')` | `POST /onboarding/plans` | 본인·현재 학기에서 계획과 자격증을 한 트랜잭션으로 저장 | 🟨 |
| 계획 목록 | `from('plans').select` | `GET /plans` | 본인·지금 학기만, 유형 → 시작 주차 → ID 순 배열. 예보 기록 이월을 위해 생성·수정 시각 반환 (#23) | ✅ |
| 계획 하나 | `from('plans').select.eq(id)` | `GET /plans/{id}` | 본인·지금 학기만 | 🟨 |
| 계획 추가 | count 확인 후 insert | `POST /plans` | 201, 학기당 30개, semester_id 자동. 수업·활동·프로젝트(#23), 내 유형(#52) | 🟨 |
| 여러 계획 추가 (시간표) | `insert([...])` | `POST /plans/bulk` | 30개 제한과 전체 롤백 | 🟨 |
| 계획 수정 / 그만두기 | `from('plans').update` | `PATCH /plans/{id}`, `POST /plans/{id}/stop`, `POST /plans/{id}/restart` | 본인·지금 학기만 | 🟨 |
| 계획 삭제 | `from('plans').delete` | `DELETE /plans/{id}` | 기록도 함께 삭제 (`study_logs.plan_id` CASCADE) | 🟨 |
| 개강일 변경 시 주차 재계산 | 화면에서 계획마다 update | (`PUT /semesters/current` 처리 중 서버가 일괄) | `PlanWeekRecalculationService`, B 담당 학기 API 응답 계약 검토 필요 | 🟨 |
| 자격증 목록 | `from('certificates').select` | `GET /certificates?q=` | 공용 + 본인 직접 추가 회차. 이름 부분 검색, 이름·시험일·ID 순 (#25) | ✅ |
| 내가 고른 회차 | `from('user_certificates')` | `GET/POST /me/certificates`, `PATCH/DELETE /me/certificates/{certificateId}` | 지금 학기만, 학습 1~40h, 준비 1~16주 | 🟨 |
| 직접 추가 | insert 두 번 | `POST /certificates/custom` | 20개 제한, 회차와 학기 선택을 **한 트랜잭션**에서 생성 | 🟨 |
| 직접 추가 삭제 | `from('certificates').delete` | `DELETE /certificates/{id}` | 내 회차만 삭제하며 연결된 모든 학기의 선택도 삭제 | 🟨 |

## 3. 인증 설계 (A)

Spring Security `oauth2Login()`을 쓰지 않고 OAuth 흐름을 직접 구현한다.

```
1. 프론트: code_verifier·state 생성 → Google 인가 화면으로 이동 (PKCE, S256)
2. Google → 프론트 /auth/callback?code=...&state=...  (프론트가 state 확인)
3. 프론트 → POST /auth/google { code, codeVerifier, redirectUri }
4. 서버 → https://oauth2.googleapis.com/token 에서 code 교환 (client_secret 은 서버에만)
5. 서버 → id_token 검증: Google JWKS 서명, iss, aud(=우리 client_id), exp, email_verified
6. 서버 → users(google_sub) 조회/생성. 처음이면 profiles + 첫 semesters 생성 (한 트랜잭션)
7. 서버 → Access JWT(본문, 약 30분) + Refresh 토큰(HttpOnly·Secure·SameSite 쿠키, 약 14일)
8. 이후 요청: Authorization: Bearer <access>. 만료 시 POST /auth/refresh (Refresh 토큰 교체)
```

- `redirectUri`는 서버 설정의 허용 목록에 있는 값만 받는다(NFR-SEC-4).
- Refresh 토큰은 DB에 해시만 저장하고, 재발급마다 새 토큰으로 교체한다. 이미 쓴 토큰이 다시 오면 그 사용자의 토큰을 모두 폐기한다.
- 필요한 설정: `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `JWT_SECRET` (`.env.example`).
- 프론트 연동(PKCE 예시, 토큰 보관, 재발급 중복 방지, 오류 코드): [`FRONTEND_AUTH.md`](FRONTEND_AUTH.md)
- JWT 라이브러리: Nimbus(`spring-boot-starter-oauth2-resource-server`의 `NimbusJwtEncoder`/`NimbusJwtDecoder`). Access JWT 는 HS256, claim 은 `iss`·`sub`(사용자 id)·`iat`·`exp`·`jti` 만 둔다(`global/security/jwt/JwtTokenProvider`). Google id_token 검증도 같은 라이브러리로 한다.
- Google Cloud Console에 새 OAuth 클라이언트(웹)를 만들고 리디렉션 URI `http://localhost:5173/auth/callback`(+ 운영 주소)을 등록한다.

## 4. 테이블 · DB 함수 이전

### 테이블

| 원본 (PostgreSQL) | 이전 후 (MySQL) | 담당 | 바꿀 점 |
|---|---|---|---|
| `auth.users` | `users`, `refresh_tokens` | A | 직접 생성. `google_sub` UNIQUE |
| `profiles` | `profiles` | A | 학기 설정 칸 없음(학기 설정은 `semesters`에만, PR #5 합의). `current_semester_id`는 B 마이그레이션(`V202611292142__create_semesters`)에서 추가, FK `ON DELETE SET NULL` |
| `semesters` | `semesters` | B | 학기 설정을 여기에만 둔다. 원본 `daily_hours smallint[7]` → 요일별 컬럼 7개(`mon_hours`~`sun_hours` TINYINT, 0~24 CHECK). 한 주 합계(`available_hours`)는 저장하지 않고 계산. `study_style`은 원본처럼 NOT NULL 기본값 `STEADY`(JSON은 소문자 `steady`·`normal`·`cram`) |
| `plan_categories` | `plan_categories` | B | 삭제 시 `plans.category_id` SET NULL. 원본의 (`category_id`, `user_id`) 복합 FK는 MySQL에서 SET NULL과 함께 쓸 수 없어 소유권은 `CategoryService.requireOwned`가 확인 |
| `certificates` | `certificates` | C | `V202612232116__create_certificates.sql`에서 공용과 개인 회차를 함께 관리. 공용은 `owner_id IS NULL`, 개인은 회원 탈퇴 시 CASCADE |
| `plans` | `plans` | C | `V202612232045__create_plans.sql`. DTO·엔티티·CHECK 검증. `study_days`는 월~일 순 7비트(월=1, 일=64). 내 유형 FK와 `CUSTOM` 유형은 #52에서 추가 |
| `user_certificates` | `user_certificates` | C | BIGINT ID, 사용자·자격증·학기 조합 UNIQUE |
| `study_logs` | `study_logs` | B | plan_id·certificate_id 중 정확히 하나. 원본 `date` → `study_date`(응답은 `date`). `UNIQUE NULLS NOT DISTINCT` → 계획용·자격증용 UNIQUE 두 개. 날짜 범위 인덱스 |
| `ai_usage` | `ai_usage` | B | `INSERT ... ON DUPLICATE KEY UPDATE`. `day`·`count` → `usage_date`·`used_count` (SQL 키워드와 겹침) |

### PostgreSQL → MySQL 타입

| PostgreSQL | MySQL | 메모 |
|---|---|---|
| `uuid` PK | `BIGINT AUTO_INCREMENT` | 새로 시작하므로 정수 PK |
| `timestamptz` | `DATETIME(6)` (UTC) | JPA `Instant` |
| `smallint[]`, `text[]` (`daily_hours`, `study_days`) | 별도 테이블 또는 `JSON` | 담당자가 PR에서 결정·기록 |
| `text` + CHECK(enum 값) | `VARCHAR` + `@Enumerated(STRING)` | |
| `numeric` (0.5 단위 시간) | `DECIMAL(4,1)` | |
| RLS 정책 | 없음 | Service 소유권 확인 + 테스트 |

### SQL 함수 · 트리거

| 원본 | 하던 일 | 옮길 위치 | 담당 | 상태 |
|---|---|---|---|---|
| `handle_new_user`, `create_first_semester` | 가입 시 프로필·첫 학기 생성 | `UserService.createProfileWithFirstSemester` → `SemesterService.createFirstSemester(userId)` (Google·데모 가입 모두) | A·B | ✅ |
| `hook_google_only_signup` | Google·데모만 가입 | 가입 경로가 `POST /auth/google` 과 `POST /auth/demo`(local·dev 전용, `@hakgi.test` 만) 뿐이라 별도 코드 없음 | A | ✅ |
| `stamp_privacy_agreed_at` | 동의 시각 한 번만 기록 | `Profile.agreePrivacy(now)` + `UserService.updateMe` (서버 시각) | A | ✅ |
| `delete_my_account` | 탈퇴(데모 차단) | `UserService.deleteMe` (`USER_DEMO_ACCOUNT_CANNOT_DELETE`) | A | ✅ |
| `reset_my_data` | 체험 계정 전체 초기화 | (필요 시) `UserService` | A | ⬜ |
| `sync_current_semester` | 학기 설정을 지금 학기 행에 복사 | 옮기지 않음: 학기 설정을 `semesters` 에만 둬서 복사할 일이 없음 | B | - |
| `current_semester_id` | 지금 학기 id | `CurrentSemesterService.get` (user 도메인) | B | 🟨 |
| `fill_semester_id` | 새 계획·자격증·기록에 지금 학기 자동 채움 | plans 등록은 `SemesterService.lockCurrentForPlans` → `CurrentSemesterService.getForUpdate` 및 소유권 확인. 기록도 같은 방식 (`StudyLogService.save`). 자격증은 해당 PR에서 연동 | B·C | 🟨 |
| `switch_semester` | 학기 전환 | `SemesterService.switchSemester` (지금 학기 변경은 user 도메인 `CurrentSemesterService`) | B | 🟨 |
| `start_next_semester` | 다음 학기 시작 | `SemesterService.startNextSemester` | B | 🟨 |
| `reset_current_semester` | 이번 학기 초기화 | `SemesterService` | B | ⬜ |
| `enforce_category_limit` | 내 유형 10개 | `CategoryService.create` 프로필 행 잠금 후 집계, 409 `CATEGORY_LIMIT_EXCEEDED` | B | 🟨 |
| `consume_ai_quota` | AI 하루 20회 | `AiQuotaService.consume` (P0031 → `AI_QUOTA_EXCEEDED`) | B | 🟨 |
| `enforce_plan_limit` | 계획 30개 (P0030) | `PlanService.create` 학기 행 잠금 후 집계, 409 `PLAN_LIMIT_EXCEEDED` | C | ✅ |
| `save_onboarding_plans` | 온보딩 일괄 저장 | `OnboardingService` | C | 🟨 |
| `enforce_own_certificate_limit` | 직접 추가 자격증 20개 | `CustomCertificateService` | C | 🟨 |
| `set_updated_at` | 수정 시각 | `BaseTimeEntity` (JPA Auditing) | 공통 | ✅ |
| `reset_demo_account` | (원본에서 삭제됨) | 옮기지 않음 | - | - |

### 공용 데이터

- 자격증 회차 15건은 원본 Yeboseyo-team/YBSY-BACKEND의 cf470d6 `supabase/seed.sql`에서 `V202612232117__seed_certificate_rounds.sql`로 이전했다. 원본 기준일은 2026-10-14이며 2027년 정보처리 회차는 아래 #28 내용을 따른다. 과거 회차도 포함하며 모든 일정의 공식 공고 검증은 완료되지 않았다. 원본 UUID 대신 BIGINT ID를 생성하며 사용자별 선택 데이터는 이전하지 않았다.

### #25 자격증 회차 검색 (FR-04-1, FR-04-2·4 조회 부분)

- `GET /certificates?q=정보처리`는 로그인한 사용자의 회차와 공용 회차를 200 배열로 반환한다. 미인증은 401이다. 학기별 선택 목록과 달리 현재 학기 설정이 필요 없다.
- 원본 RLS는 `CertificateRepository.searchVisible`에서 공용 또는 인증된 사용자 소유인지 검사한다. 검색 조건은 두 범위에 모두 적용한다. 검색어가 없거나 공백이면 전체 조회하며, 앞뒤 공백을 제거하고 대소문자를 구분하지 않는다. `%`와 `_`도 문자 그대로 검색한다.
- 응답 필드는 `id`, `name`, `round`, `applyStart`, `applyEnd`, `examDate`, `examEndDate`, `scheduleStatus`, `registrationVerified`, `prepWeeks`, `defaultStudyHours`, `sourceUrl`, `custom`이다. 소유자 ID 대신 직접 등록 여부를 반환한다. 접수가 끝난 회차도 포함한다.
- **프론트 연동(FR-04-2·4, NFR-LEGAL-2)** 화면에서 공식 확인된 단일 시험일만 확정 D-day로 표시한다. 미확인·예상 공용 회차도 저장된 날짜를 반환하며 `scheduleStatus`로 확정 여부를 구분한다. `registrationVerified`가 false인 공용 회차의 날짜만으로 확정 접수 가능 여부를 판단하지 않는다. 확인된 마감일이 지난 회차는 “접수 마감”으로 표시한다.
- 일정 옆에 “최종 일정은 시행 기관에서 확인하세요.”를 표시하고 `sourceUrl`이 있으면 시행 기관 공고로 연결한다. 값이 없으면 링크만 생략하고 안내 문구는 유지한다. 공용 회차를 이전할 때는 시행 기관 공고와 일정, 출처 URL을 대조한다.
- 접수 시작일 ≤ 마감일 < 시험일을 검증한다. 공용은 생성 컬럼 `public_key`와 이름·회차, 개인은 소유자와 이름·회차로 중복을 방지한다. 기본 준비 기간은 1~16주, 주당 시간은 1~40시간(소수 첫째 자리까지)이다.
- 학기별 회차 선택과 접수 마감 검증은 아래 회차 선택 연동에 정리한다. 개인 회차 직접 등록·삭제 및 20개 제한은 아래 직접 추가 연동에 정리한다.

- 기사·산업기사 2026년 정기 3회의 Q-Net 시험 기간은 DB에 저장한다. 미확인 상태인 공용 검색 API에서도 저장된 기간을 반환하되 확정된 개인 시험일로 표시하지 않는다. `examDate`는 기간 시작일, `examEndDate`는 종료일이다. 종료일이 null이면 단일 날짜 또는 원본에 종료일이 없는 회차다. 개인 응시일은 시행 기관에서 확인해야 한다. 2027년 정보처리 회차는 아래 #28 내용을 따른다.

- 일정 상태는 `scheduleStatus`로 전달한다. `verified`는 공식 공고의 접수 기간과 단일 시험일을 대조한 회차, `unverified`는 확인이 끝나지 않은 회차, `estimated`는 원본에 예상 일정으로 명시된 회차다. DB에는 기존 대문자 enum을 유지하고 JSON에서만 소문자를 사용한다.
- 프론트는 `unverified`를 “공식 일정 확인 필요”, `estimated`를 “예상 일정 · 공식 확인 필요”로 표시하고 확정 D-day나 접수 가능 여부를 단정하지 않는다. 공용 회차는 `registrationVerified`로 접수 기간의 확인 여부를 별도로 판단하며 값이 없으면 미확인으로 취급한다. 프론트가 이 상태를 처리하기 전에는 반환된 날짜만으로 접수 상태나 확정 D-day를 표시하면 안 된다. 회차 선택 정책은 아래 회차 선택 연동에 정리한다. 직접 추가 회차는 사용자가 입력한 날짜를 반환하되 미확인으로 표시한다.
- 2026년 기사 3회 4건은 전체 시험 기간은 확인했지만 개인 시험일이 확정된 것이 아니므로 `unverified`다. 2027년 정보처리 회차는 아래 #28 내용을 따른다. 공식 공고 대조와 상태 갱신 전에는 미확인 회차를 확정 일정으로 사용하지 않는다.

### #23 계획 목록과 단건 등록 연동

- 인증된 사용자만 호출한다. 사용자와 학기 ID는 서버가 선택한다. `SemesterService.currentForPlans`와 `lockCurrentForPlans`는 소유한 현재 학기를 반환하며 없으면 404 `SEMESTER_NOT_FOUND`다.
- `GET /plans`는 목록이 없으면 200과 빈 배열을 반환한다. `POST /plans`는 생성한 계획 한 건을 201로 반환한다.
- 제목은 앞뒤 공백을 제거한 1~30자다. 같은 사용자·학기에서 중복되면 409 `PLAN_TITLE_DUPLICATED`다. 주당 시간은 0.5~60시간을 0.5 단위로 받는다. 학점·주차·요일은 JSON 정수만 허용하며 소수나 문자열은 400 `INVALID_INPUT`으로 거절한다.
- `type`은 class, activity, project, custom 중 하나다. `priority`는 high, normal, low 중 하나다. `loadLevel`은 low, normal, high, custom이며 생략 또는 null이면 normal이다. `studyDays`는 월=0~일=6의 중복 없는 배열이다.
- 수업은 `credits` 1~12가 필수다. 두 시험 모두 있으면 시험 옵션을 생략한다. 시험이 없으면 `noExam=true`, 하나만 있으면 `examOnly=midterm` 또는 `final`을 보낸다. 모순된 조합은 400 `PLAN_INVALID_CLASS_OPTION`이다.
- `startWeek`·`endWeek` 또는 `startDate`·`endDate` 한 쌍을 받는다. 날짜와 주차를 함께 보내면 날짜에서 계산한 주차와 일치해야 한다. 날짜가 학기와 일부 겹치면 1~16주로 제한하고 원래 날짜를 보존한다. 개강일이 없거나 역순 또는 완전히 학기 밖인 날짜는 400 `PLAN_INVALID_PERIOD`다.
- 등록과 학기 전환은 READ COMMITTED에서 먼저 사용자 프로필을 잠그고 현재 학기 ID를 읽은 뒤 해당 학기 행을 잠근다. 전환을 기다린 등록은 전환 후 학기에 저장된다. 목록은 기존 읽기 전용 조회를 사용한다. 학기를 떠날 때 `PlanQueryService.hasPlans(userId, semesterId)`로 계획이 있으면 삭제를 막는다. 일괄 등록과 온보딩도 같은 잠금 규칙이 필요하다.
- 내 유형 계획은 `type: custom`과 `categoryId`로 저장한다(#52). `categoryId`가 없으면 "기타"다. `custom`이 아닌 계획에 지정하면 400 `INVALID_INPUT`, 없거나 다른 사용자의 유형이면 404 `CATEGORY_NOT_FOUND`다. 유형 추가·삭제도 프로필 행을 먼저 잠가 계획 등록·수정과 차례로 처리한다.

### 온보딩 계획·자격증 일괄 저장

- `POST /onboarding/plans`는 계획과 자격증을 요청당 각각 최대 30개 받는다. 초과하면 400 `INVALID_INPUT`이며 저장하지 않는다. 현재 학기를 잠근 뒤 계획과 자격증 선택을 한 트랜잭션으로 저장하며 하나라도 실패하면 전체를 롤백한다. 직접 추가 회차의 사용자당 20개 제한도 별도로 적용한다.
- 본인 직접 추가 회차는 접수 마감일을 검사하지 않는다. 공용 회차는 접수 기간이 공식 확인됐고 마감된 경우에만 거절한다. 기존 선택은 준비 기간과 주당 학습 시간을 갱신한다.
- 직접 입력한 자격증은 같은 이름과 시험일의 본인 회차를 우선 재사용한다. 새 회차는 접수 시작을 한국 날짜 기준 저장일, 종료를 시험 전날로 자동 채우며 자동 날짜 여부를 응답한다.
- 온보딩에서 날짜와 주차를 함께 보내면 날짜를 기준으로 주차를 재계산한다. 직접 추가·삭제 PR을 선행하고 머지 후 최신 main과 통합 확인한다.

### 계획 단건·수정·삭제·중단 및 일괄 등록

- `GET /plans/{id}`, `PATCH /plans/{id}`, `POST /plans/{id}/stop`, `POST /plans/{id}/restart`, `DELETE /plans/{id}`는 인증 사용자와 현재 학기의 계획만 대상으로 한다. 다른 사용자나 학기의 계획은 404다.
- `PATCH`는 생략된 필드를 유지한다. 수업 학점과 시험 방식은 명시적 null로 지울 수 있다. `studyDays`도 생략하면 유지하며 null 또는 빈 배열은 요일을 모두 지운다. 단건 생성·일괄 생성·수정은 날짜와 주차를 함께 받을 때 일치 여부를 검증하고, 학기에 일부 겹친 날짜는 1~16주로 제한한다. `categoryId`도 생략하면 유지하고 명시적 null이면 "기타"가 된다. 유형을 `custom`이 아닌 값으로 바꾸면 연결이 풀린다.
- 중단은 서버 시각을 저장하며 반복 중단은 기존 시각을 유지한다. 재시작은 중단 시각을 지운다. `POST /plans/bulk`는 `plans` 배열의 항목을 한 트랜잭션으로 생성하며, 기존 건수 포함 30개 제한과 제목 중복을 검사하고 실패 시 전체를 취소한다.
- 프론트 연동: 응답 `stoppedAt`은 날짜가 아니라 UTC 시각이다. 예보·화면에서 한국 날짜가 필요하면 `Asia/Seoul`로 변환한 `YYYY-MM-DD`를 사용한다. 예: `new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(stoppedAt))`. 문자열 앞 10자를 자르면 한국 자정 전후에 날짜가 틀릴 수 있다. 중단 당일까지 예보에 포함하고, 재시작 시 `stoppedAt`은 null이다. 프론트 적용 및 통합 테스트는 프론트 담당자와 확인한다.
- 계획을 삭제하면 그 계획의 학습 기록도 함께 삭제된다 (`study_logs.plan_id` FK `ON DELETE CASCADE`, #43).
- 계획 목록·단건 등록 PR #24와 주차 재계산 PR #30이 머지된 `main`을 기준으로 한다.

### 개강일 변경 시 계획 주차 재계산

- `PUT /semesters/current`는 프로필 → 현재 학기 순서로 잠그고, 개강일이 바뀌면 `PlanWeekRecalculationService`를 같은 트랜잭션에서 호출한다. C의 계획 생성·수정과 학기 전환이 같은 순서의 잠금을 사용해야 한다. 실패하면 학기 설정과 계획 변경이 모두 롤백된다.
- 날짜 기반 계획만 재계산한다. 개강일부터 7일이 1주차이며, 일부만 학기와 겹치면 1~16주로 제한한다. 전부 학기 밖이면 날짜와 기존 주차를 보존한다. 주차로 지정한 계획과 다른 사용자의 계획은 바꾸지 않는다.
- 학기 설정 응답에는 기존 학기 필드와 함께 `recalculatedPlanCount`(주차 변경 건수), `outsidePlanCount`(학기 밖이라 유지한 건수)를 추가한다. 개강일이 같으면 두 값은 0이다. 프론트는 `outsidePlanCount`가 0보다 크면 사용자가 계획 기간을 고칠 수 있도록 안내한다.
- 학기 설정 API는 B 담당이다. PR에서 응답 필드 추가와 범위 밖 처리, 잠금 순서를 담당자 및 프론트 담당자와 검토한다. 내 유형은 B 담당 작업으로 이 변경에 포함하지 않는다. 선행 계획 PR #24 머지 후 최신 `main` 기준으로 변경분과 충돌을 확인한다.

### #28 2027년 정보처리 시험 일정

- [고용노동부 2027년도 국가기술자격 검정시행계획](https://www.moel.go.kr/news/notice/noticeView.do?bbs_seq=20261100752) 원문 4쪽, 16쪽, 별첨 2를 2026-12-25 확인했다. 두 종목의 각 1·2·3회 필기·실기 접수와 시험 일정을 반영한다. 3회 필답형 실기는 2027-11-06 단일 시험일이므로 `verified`다. 다른 회차는 공식 전체 시험기간이며 개인 시험일은 별도로 확인해야 하므로 `unverified`다.
- 예상인 공용 회차는 ID·준비기간·학습시간을 유지하며 공식 일정으로 갱신한다. 기존 미확인 날짜와 출처는 보존한다. 기존 확정 회차의 날짜와 출처는 보존하고 연간 공고와 충돌하면 미확인으로 전환한다. 개인 회차는 변경하지 않는다. 기존 정보처리기사 1회 필기의 정식명이 없으면 예상 회차의 ID를 유지하며 정식명으로 변경한다. 정식명과 이전 예정명이 함께 있다면 두 ID를 보존하면서 검색 목록에는 접수 기간 확인, 시험일 확인 순으로 우선 표시하고 확인 상태가 같으면 정식명을 표시한다. 예정명 회차가 우선되거나 기존 선택에 연결된 경우에도 공용 회차 응답의 이름은 정식명으로 표시하며, 개인 회차 이름은 변경하지 않는다. 기존 선택 ID를 삭제·변경하지 않고 동일 사용자·학기의 두 이름 간 중복 선택을 차단한다. 기존에 두 이름을 모두 선택한 데이터는 자동 삭제하지 않는다.
- 이번 작업은 정보처리기사·산업기사를 다룬다. SQLD·ADsP·빅데이터분석기사·전산회계 1급·유통관리사 2급은 향후 시행기관 공고를 확인해 추가한다. 한국사는 별도 PR #33에서 진행한다.

### 회차 선택 연동

- `GET/POST /me/certificates`, `PATCH/DELETE /me/certificates/{certificateId}`는 현재 학기의 본인 선택을 사용한다. 학기 전환과 선택 생성은 사용자 프로필·학기 순으로 잠근다. 미확인·예상 공용 회차도 선택할 수 있으나 `registrationVerified`가 참인 공용 회차의 접수 마감이 지나면 선택할 수 없다. 직접 추가 회차는 본인만 선택하며 이미 접수했을 수 있으므로 접수 마감일이 지나도 선택할 수 있다. 공용 접수 기간이 미확인이면 마감으로 단정하지 않고 공식 확인을 안내한다. 정보처리기사의 이전 예정명과 정식명은 같은 공용 회차로 중복 선택을 검사한다.
- 학기 초안 삭제 시 자격증 선택 존재 여부를 함께 확인한다. 학기 도메인 담당자의 PR 검토가 필요하다. 기존에 서로 다른 두 ID로 모두 선택된 데이터는 우선 유지하므로 별도 정리 정책이 필요하다.

### 자격증 직접 추가·삭제

- `POST /certificates/custom`은 본인 회차와 현재 학기의 선택을 한 트랜잭션에서 생성한다. 사용자당 직접 추가 회차는 20개까지며, 사용자 프로필과 학기를 잠가 동시 등록에도 제한을 지킨다.
- `DELETE /certificates/{id}`는 본인이 직접 추가한 회차만 삭제한다. 공용 또는 다른 사람의 회차는 404이며 회차에 연결된 모든 학기의 선택은 함께 삭제한다.
- 입력하지 않은 접수 날짜는 시험 전날 또는 입력한 접수 종료일로 채운다. 응답의 `applyStartInferred`, `applyEndInferred`는 각각 true(자동 채움), false(직접 입력), null(출처 미상)을 뜻한다. 자동·출처 미상 날짜를 공식 일정으로 단정하지 않는다.
- 데이터베이스 변경은 회차 선택 PR의 마이그레이션보다 뒤에 적용해야 한다. 한국사 PR #33과 회차 선택 PR이 머지된 뒤 최신 main과 통합 확인한다.

- `registrationVerified` 응답은 공용 회차 접수 기간이 공식 공고와 대조된 경우에만 true다. 기존 `verified` 공용 회차는 접수 기간과 시험일을 모두 확인한 기존 계약이므로, 별도 저장 플래그가 없어도 true로 계산한다. 개인 회차는 false다. 시험 기간이 공고됐지만 개인 시험일이 정해지지 않은 2027년 정보처리 회차는 `scheduleStatus=unverified`이면서 `registrationVerified=true`일 수 있다. 공고의 접수 기간을 독립적으로 대조한 회차만 별도 저장 컬럼을 true로 설정한다. 따라서 뒤늦게 적용된 기존 VERIFIED 일정도 확인된 접수 기간으로 처리되며, 불일치로 UNVERIFIED가 되면 자동으로 미확인 처리된다. 일정 갱신 시 접수 기간 확인 여부도 함께 갱신해야 한다. 같은 테이블을 변경하는 PR #33은 가능한 먼저 머지하고, 운영 환경은 Flyway 버전 순서를 지켜 적용해야 한다.

### #28 2027년 한국사능력검정시험 심화

- 제82~86회 시험일과 정기접수 전체 기간은 [시행 기관 시험 일정](https://www.historyexam.go.kr/web/info/introduce/schedule)에서 확인했다. 시·도별 접수 시작일과 취소 좌석 접수는 별도 확인이 필요하다.
- `V202612241610__add_2027_korean_history_rounds.sql`은 공용 회차가 없을 때만 추가한다. 기존 공용 확정 회차의 접수 시작·종료일, 시험일 또는 시험 종료일이 공고와 다르면 날짜는 보존하고 `UNVERIFIED`로 바꾼다. 이미 미확인·예상인 회차는 상태를 유지한다. 개인 회차는 수정하지 않으며 공용 회차의 등록을 막지 않는다. 불일치한 날짜의 정정은 공식 공고를 다시 확인한 뒤 별도 처리한다.
- 준비 4주·주당 5시간은 기존 시드의 서비스 기본값이며 시행 기관이 제공한 값이 아니다.
