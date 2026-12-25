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
| Google 로그인 | `supabase.auth.signInWithOAuth` | `POST /auth/google` | 인가 코드 교환, id_token 검증, 첫 로그인이면 사용자·프로필·첫 학기 생성 후 현재 학기로 지정 (`AuthService`·`UserService` → B `SemesterService.createFirstSemester`, 한 트랜잭션) | FR-01-1, FR-01-6 | 🟨 |
| 토큰 재발급 (세션 유지) | supabase-js 자동 갱신 | `POST /auth/refresh` *(추가)* | Refresh 토큰(HttpOnly 쿠키) 교체 발급, 폐기된 토큰 재사용 시 그 사용자 토큰 전부 폐기 (`RefreshTokenService.rotate`) | FR-01-3 | 🟨 |
| 로그아웃 | `supabase.auth.signOut` | `POST /auth/logout` | 이 기기의 Refresh 토큰 삭제 + 쿠키 삭제 (`RefreshTokenService.delete`) | FR-01-5 | 🟨 |
| 가입 제한 | `hook_google_only_signup` | (로그인 API 안) | Google 계정만. 데모(@hakgi.test)는 아래 데모 로그인으로 (가입 경로가 `/auth/google` 뿐이라 자동으로 지켜짐) | FR-01-2 | 🟨 |
| 데모 로그인 | `VITE_DEMO_LOGIN` + 비밀번호 로그인 | `POST /auth/demo` *(추가)* | `local`·`dev` 프로필에서만 빈 생성(`@Profile`), 그 외 404. `@hakgi.test` 만, 없으면 생성 (`DemoAuthService`) | FR-01-7 | 🟨 |
| 내 정보 조회 | `from('profiles').select` | `GET /me` | `UserService.getMe` | | 🟨 |
| 내 정보·학기 설정 수정 | `from('profiles').update` + 트리거 | `PATCH /me` | 이름·동의만 (`UserService.updateMe`). 동의 시각은 처음 한 번만 서버 시각으로 기록. 학기 설정은 B `PUT /semesters/current` 로 분리 (#18) | FR-02-3~5, FR-09-1 | 🟨 |
| 회원 탈퇴 | `rpc('delete_my_account')` | `DELETE /me` | 데모 계정 차단(`USER_DEMO_ACCOUNT_CANNOT_DELETE`, 원본 P0040), 모든 데이터 CASCADE 삭제 (`UserService.deleteMe`) | FR-09-2 | 🟨 |

### B. 학기 · 내 유형 · 기록 · AI

| 기능 | 원본 | API | 서버 규칙 | 상태 |
|---|---|---|---|---|
| 학기 목록 | `from('semesters').select` | `GET /semesters` | 개강일 순, 설정 중인 학기는 맨 뒤, 지금 학기에 `current` (`SemesterService.getMySemesters`) | 🟨 |
| 학기 설정 수정 | `from('profiles').update` + `sync_current_semester` | `PUT /semesters/current` *(B 로 분리)* | 지금 학기 설정 전체 저장. 개강일 필수, 요일별 0~24·합계 1 이상, 시험 주차 1~16·중간 < 기말 (DTO + `Semester.changeSettings` + DB CHECK `chk_semesters_daily_hours_total`) (`SemesterService.updateCurrentSettings`) | 🟨 |
| 학기 전환 | `rpc('switch_semester')` | `POST /semesters/{id}/switch` | 빈 학기는 떠날 때 삭제, 남의 학기 404 `SEMESTER_NOT_FOUND`(원본 P0041) (`SemesterService.switchSemester`). 개강일과 계획이 모두 없을 때만 삭제. user_certificates·study_logs 추가 시 각 데이터도 확인 필요 | 🟨 |
| 다음 학기 시작 | `rpc('start_next_semester')` | `POST /semesters` | 설정 일부 이어 씀, 개강일만 비움 | ⬜ |
| 이번 학기 초기화 | `rpc('reset_current_semester')` | `POST /semesters/current/reset` | 데모 계정 차단 | ⬜ |
| 학기 파일 불러오기 | 화면에서 여러 번 insert | `POST /semesters/current/import` | **한 트랜잭션으로** | ⬜ |
| 내 유형 목록·추가·삭제 | `from('plan_categories')` | `GET/POST /categories`, `DELETE /categories/{id}` | 10개 제한, 이름 1~10자 | ⬜ |
| 기록 목록 | `from('study_logs').select` | `GET /logs?from=&to=` | 지금 학기만 | ⬜ |
| 기록 저장 | 있으면 update, 없으면 insert | `PUT /logs` | 같은 날 같은 일은 한 줄 (UPSERT) | ⬜ |
| 기록 삭제 | `from('study_logs').delete` | `DELETE /logs/{id}` | | ⬜ |
| AI 추천 | Edge Function `estimate-hours` | `POST /ai/estimate` | kind 4종, 저장 안 함, 프롬프트 인젝션 가드 | ⬜ |
| AI 횟수 차감 | `rpc('consume_ai_quota')` | (`/ai/estimate` 안) | 하루 20회, UPSERT +1 | ⬜ |

### C. 온보딩 · 계획 · 자격증

| 기능 | 원본 | API | 서버 규칙 | 상태 |
|---|---|---|---|---|
| 온보딩 계획·자격증 저장 | `rpc('save_onboarding_plans')` | `POST /onboarding/plans` | 한 트랜잭션 | ⬜ |
| 계획 목록 | `from('plans').select` | `GET /plans` | 본인·지금 학기만, 유형 → 시작 주차 → ID 순 배열 (#23) | ✅ |
| 계획 하나 | `from('plans').select.eq(id)` | `GET /plans/{id}` | 본인·지금 학기만 | 🟨 |
| 계획 추가 | count 확인 후 insert | `POST /plans` | 201, 학기당 30개, semester_id 자동. 수업·활동·프로젝트 구현, 내 유형 연동 대기 (#23) | 🟨 |
| 여러 계획 추가 (시간표) | `insert([...])` | `POST /plans/bulk` | 30개 제한과 전체 롤백 | 🟨 |
| 계획 수정 / 그만두기 | `from('plans').update` | `PATCH /plans/{id}`, `POST /plans/{id}/stop`, `POST /plans/{id}/restart` | 본인·지금 학기만 | 🟨 |
| 계획 삭제 | `from('plans').delete` | `DELETE /plans/{id}` | 기록 테이블 생성 시 삭제 연동 필요 | 🟨 |
| 개강일 변경 시 주차 재계산 | 화면에서 계획마다 update | (`PUT /semesters/current` 처리 중 서버가 일괄) | B·C 계약 필요 (`SemesterService.updateCurrentSettings` TODO) | ⬜ |
| 자격증 목록 | `from('certificates').select` | `GET /certificates?q=` | 공용 + 내 것 | ⬜ |
| 내가 고른 회차 | `from('user_certificates')` | `GET/POST /me/certificates`, `PATCH/DELETE /me/certificates/{certificateId}` | 지금 학기만, 학습 1~40h, 준비 1~16주 | ⬜ |
| 직접 추가 | insert 두 번 | `POST /certificates/custom` | 20개 제한, **한 트랜잭션** | ⬜ |
| 직접 추가 삭제 | `from('certificates').delete` | `DELETE /certificates/{id}` | 내 것만 | ⬜ |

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
| `plan_categories` | `plan_categories` | B | 삭제 시 `plans.category_id` SET NULL |
| `plans` | `plans` | C | `V202612232045__create_plans.sql`. DTO·엔티티·CHECK 검증. `study_days`는 월~일 순 7비트(월=1, 일=64). 내 유형 FK는 B 테이블 생성 후 추가 |
| `certificates` | `certificates` | C | 공용/개인(`owner_id`) 분리 여부 토론 |
| `user_certificates` | `user_certificates` | C | 복합 PK(user, certificate, semester) |
| `study_logs` | `study_logs` | B | plan_id·certificate_id 중 정확히 하나. 날짜 범위 인덱스 |
| `ai_usage` | `ai_usage` | B | `INSERT ... ON DUPLICATE KEY UPDATE` |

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
| `hook_google_only_signup` | Google·데모만 가입 | 가입 경로가 `POST /auth/google` 과 `POST /auth/demo`(local·dev 전용, `@hakgi.test` 만) 뿐이라 별도 코드 없음 | A | 🟨 |
| `stamp_privacy_agreed_at` | 동의 시각 한 번만 기록 | `Profile.agreePrivacy(now)` + `UserService.updateMe` (서버 시각) | A | 🟨 |
| `delete_my_account` | 탈퇴(데모 차단) | `UserService.deleteMe` (`USER_DEMO_ACCOUNT_CANNOT_DELETE`) | A | 🟨 |
| `reset_my_data` | 체험 계정 전체 초기화 | (필요 시) `UserService` | A | ⬜ |
| `sync_current_semester` | 학기 설정을 지금 학기 행에 복사 | 옮기지 않음: 학기 설정을 `semesters` 에만 둬서 복사할 일이 없음 | B | - |
| `current_semester_id` | 지금 학기 id | `CurrentSemesterService.get` (user 도메인) | B | 🟨 |
| `fill_semester_id` | 새 계획·자격증·기록에 지금 학기 자동 채움 | plans 등록은 `SemesterService.lockCurrentForPlans` → `CurrentSemesterService.getForUpdate` 및 소유권 확인. 자격증·기록은 각 PR에서 연동 | B·C | 🟨 |
| `switch_semester` | 학기 전환 | `SemesterService.switchSemester` (지금 학기 변경은 user 도메인 `CurrentSemesterService`) | B | 🟨 |
| `start_next_semester`, `reset_current_semester` | 학기 관리 | `SemesterService` | B | ⬜ |
| `enforce_category_limit` | 내 유형 10개 | `CategoryService` | B | ⬜ |
| `consume_ai_quota` | AI 하루 20회 | `AiQuotaService` | B | ⬜ |
| `enforce_plan_limit` | 계획 30개 (P0030) | `PlanService.create` 학기 행 잠금 후 집계, 409 `PLAN_LIMIT_EXCEEDED` | C | ✅ |
| `save_onboarding_plans` | 온보딩 일괄 저장 | `OnboardingService` | C | ⬜ |
| `enforce_own_certificate_limit` | 직접 추가 자격증 20개 | `CertificateService` | C | ⬜ |
| `set_updated_at` | 수정 시각 | `BaseTimeEntity` (JPA Auditing) | 공통 | ✅ |
| `reset_demo_account` | (원본에서 삭제됨) | 옮기지 않음 | - | - |

### 공용 데이터

- 자격증 회차 시드(원본 `supabase/seed.sql`)는 C 담당이 Flyway 마이그레이션(또는 `R__` 반복 마이그레이션)으로 옮긴다.

### #23 계획 목록과 단건 등록 연동

- 인증된 사용자만 호출한다. 사용자와 학기 ID는 서버가 선택한다. `SemesterService.currentForPlans`와 `lockCurrentForPlans`는 소유한 현재 학기를 반환하며 없으면 404 `SEMESTER_NOT_FOUND`다.
- `GET /plans`는 목록이 없으면 200과 빈 배열을 반환한다. `POST /plans`는 생성한 계획 한 건을 201로 반환한다.
- 제목은 앞뒤 공백을 제거한 1~30자다. 같은 사용자·학기에서 중복되면 409 `PLAN_TITLE_DUPLICATED`다. 주당 시간은 0.5~60시간을 0.5 단위로 받는다. 학점·주차·요일은 JSON 정수만 허용하며 소수나 문자열은 400 `INVALID_INPUT`으로 거절한다.
- `type`은 class, activity, project 중 하나다. `priority`는 high, normal, low 중 하나다. `loadLevel`은 low, normal, high, custom이며 생략 또는 null이면 normal이다. `studyDays`는 월=0~일=6의 중복 없는 배열이다.
- 수업은 `credits` 1~12가 필수다. 두 시험 모두 있으면 시험 옵션을 생략한다. 시험이 없으면 `noExam=true`, 하나만 있으면 `examOnly=midterm` 또는 `final`을 보낸다. 모순된 조합은 400 `PLAN_INVALID_CLASS_OPTION`이다.
- `startWeek`·`endWeek` 또는 `startDate`·`endDate` 한 쌍만 받는다. 날짜는 개강일부터 7일씩 16주 안에서 계산하며 원래 날짜를 보존한다. 개강일 없는 날짜 입력이나 역순은 400 `PLAN_INVALID_PERIOD`다.
- 등록과 학기 전환은 READ COMMITTED에서 먼저 사용자 프로필을 잠그고 현재 학기 ID를 읽은 뒤 해당 학기 행을 잠근다. 전환을 기다린 등록은 전환 후 학기에 저장된다. 목록은 기존 읽기 전용 조회를 사용한다. 학기를 떠날 때 `PlanQueryService.hasPlans(userId, semesterId)`로 계획이 있으면 삭제를 막는다. 일괄 등록과 온보딩도 같은 잠금 규칙이 필요하다.
- 후속 작업으로 B의 내 유형 테이블 생성 후 소유권 검증과 삭제 시 SET NULL, 유형 CHECK 확장을 함께 적용한다. 그전까지 `categoryId`가 있으면 400 `INVALID_INPUT`이다. 개강일 변경 시 기존 날짜 기반 계획의 일괄 재계산은 별도 연동한다.

### 계획 단건·수정·삭제·중단 및 일괄 등록

- `GET /plans/{id}`, `PATCH /plans/{id}`, `POST /plans/{id}/stop`, `POST /plans/{id}/restart`, `DELETE /plans/{id}`는 인증 사용자와 현재 학기의 계획만 대상으로 한다. 다른 사용자나 학기의 계획은 404다.
- `PATCH`는 생략된 필드를 유지한다. 수업 학점과 시험 방식은 명시적 null로 지울 수 있다. `studyDays`도 생략하면 유지하며 null 또는 빈 배열은 요일을 모두 지운다. 기간 변경 시 시작·종료 날짜 또는 주차를 한 쌍으로 보낸다. 날짜와 주차를 모두 보내면 주차가 날짜로 계산한 값과 같아야 하며 다르면 400 `PLAN_INVALID_PERIOD`다. 날짜 기준이면 원래 날짜를 보존한다. 일괄 생성도 날짜와 주차를 함께 받을 때 같은 검증을 적용하며, 기존 단건 생성은 날짜와 주차 중 한 쌍만 받는다. 내 유형은 선행 테이블 및 소유권 검증이 준비된 후 연동한다.
- 중단은 서버 시각을 저장하며 반복 중단은 기존 시각을 유지한다. 재시작은 중단 시각을 지운다. `POST /plans/bulk`는 `plans` 배열의 항목을 한 트랜잭션으로 생성하며, 기존 건수 포함 30개 제한과 제목 중복을 검사하고 실패 시 전체를 취소한다.
- 프론트 연동: 응답 `stoppedAt`은 날짜가 아니라 UTC 시각이다. 예보·화면에서 한국 날짜가 필요하면 `Asia/Seoul`로 변환한 `YYYY-MM-DD`를 사용한다. 예: `new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Seoul', year: 'numeric', month: '2-digit', day: '2-digit' }).format(new Date(stoppedAt))`. 문자열 앞 10자를 자르면 한국 자정 전후에 날짜가 틀릴 수 있다. 중단 당일까지 예보에 포함하고, 재시작 시 `stoppedAt`은 null이다. 프론트 적용 및 통합 테스트는 프론트 담당자와 확인한다.
- 현재 서버에는 학습 기록 테이블이 없어 삭제 시 기록 CASCADE는 아직 검증할 수 없다. 기록 도메인에서 plan FK 및 삭제 정책을 적용할 때 함께 확인한다. 개강일 변경 시 주차 재계산도 별도 연동이다.
- 계획 PR #24가 머지된 `main`을 기준으로 한다. 개강일 변경 시 주차 재계산은 별도 PR #30에서 진행 중이므로 머지 순서에 따라 변경 충돌을 확인한다.
