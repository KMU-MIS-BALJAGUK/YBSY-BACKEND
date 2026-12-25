# 프론트 연동 가이드: 로그인 · 세션 · 내 정보

학기예보 1차(React + Supabase)에서는 `supabase-js` 가 로그인·세션을 대신 처리했다. 이제는 **프론트와 Spring 서버가 나눠서** 한다. 이 문서는 프론트가 바꿔야 할 것과 같이 정해야 할 것을 모은다.

- 서버 API 문서: `http://localhost:8080/swagger-ui.html` (로컬 서버 실행 후)
- 서버 쪽 설계: [`MIGRATION.md`](MIGRATION.md) 3장
- 원본 프론트 문서: 원본 저장소 `docs/AUTH.md`

> 🟡 표시는 **아직 정하지 않은 것**이다. 맨 아래 "같이 정할 것"에 모았다.

---

## 1. 한눈에 보는 변화

| | 1차 (Supabase) | 이제 (Spring 서버) |
|---|---|---|
| Google 로그인 시작 | `supabase.auth.signInWithOAuth()` | 프론트가 PKCE 값을 만들고 Google 주소로 직접 이동 (2장) |
| 콜백 처리 | supabase-js 가 자동 | `/auth/callback` 에서 `POST /auth/google` 호출 |
| 세션 저장 | supabase-js 가 `localStorage` | Access 토큰은 **메모리**, Refresh 토큰은 서버가 준 **HttpOnly 쿠키** (3장) |
| 세션 갱신 | supabase-js 가 자동 | 401 을 받으면 `POST /auth/refresh` (4장) |
| 로그아웃 | `supabase.auth.signOut()` | `POST /auth/logout` (5장) |
| 프로필 조회·수정 | `from('profiles')` | `GET /me`, `PATCH /me` (6장) |
| 회원 탈퇴 | `rpc('delete_my_account')` | `DELETE /me` |
| JSON 이름 | `snake_case` (`display_name`) | **`camelCase`** (`displayName`) |
| 시각 | ISO 문자열 | ISO 8601 UTC 문자열 (예: `2026-11-29T03:00:00Z`). 시간대 변환은 프론트 |
| 오류 | Supabase 오류 객체 | `{ code, message, fieldErrors? }`. **`code` 로 분기** (8장) |

---

## 2. Google 로그인

```
[로그인 화면] 버튼 클릭
   │ ① codeVerifier·state 만들어 sessionStorage 에 저장
   │ ② Google 인가 주소로 이동 (code_challenge = SHA-256(codeVerifier))
   ▼
[Google] 계정 선택·동의
   ▼
[프론트 /auth/callback?code=...&state=...]
   │ ③ state 가 저장한 값과 같은지 확인 (다르면 중단)
   │ ④ POST /auth/google { code, codeVerifier, redirectUri }   ← credentials: 'include'
   ▼
[서버] Google 과 코드 교환 · id_token 검증 · 처음이면 가입
   ▼
응답 본문 { accessToken, accessTokenExpiresAt }  +  Set-Cookie: refresh_token (HttpOnly)
   ▼
[프론트] accessToken 을 메모리에 저장 → GET /me → 온보딩 필요하면 /onboarding, 아니면 returnTo
```

### 2-1. 로그인 시작 (예시)

```ts
// src/features/auth/google.ts
const GOOGLE_CLIENT_ID = import.meta.env.VITE_GOOGLE_CLIENT_ID; // 공개돼도 되는 값
const REDIRECT_URI = `${window.location.origin}/auth/callback`;

function base64url(bytes: Uint8Array): string {
  return btoa(String.fromCharCode(...bytes)).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function randomString(byteLength = 32): string {
  return base64url(crypto.getRandomValues(new Uint8Array(byteLength))); // 32바이트 → 43글자
}

async function sha256(text: string): Promise<Uint8Array> {
  return new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text)));
}

export async function startGoogleLogin() {
  const codeVerifier = randomString(); // 43~128글자여야 한다 (서버가 검사)
  const state = randomString(16);
  sessionStorage.setItem("pkce_verifier", codeVerifier);
  sessionStorage.setItem("oauth_state", state);

  const params = new URLSearchParams({
    client_id: GOOGLE_CLIENT_ID,
    redirect_uri: REDIRECT_URI,
    response_type: "code",
    scope: "openid email profile", // openid 가 없으면 서버가 사용자를 확인할 수 없다
    code_challenge: base64url(await sha256(codeVerifier)),
    code_challenge_method: "S256",
    state,
  });
  window.location.assign(`https://accounts.google.com/o/oauth2/v2/auth?${params}`);
}
```

- **PKCE**: `codeVerifier` 는 브라우저에만 있고, Google 에는 그 해시(`code_challenge`)만 간다. 누가 `code` 를 가로채도 `codeVerifier` 가 없으면 서버가 교환하지 못한다.
- **state**: 다른 사이트가 우리 콜백 주소로 남의 `code` 를 밀어 넣는 공격(CSRF)을 막는다. 콜백에서 반드시 비교한다.

### 2-2. 콜백 처리 (예시)

```ts
// /auth/callback 페이지
const url = new URL(window.location.href);
const code = url.searchParams.get("code");    // URLSearchParams 가 URL 디코딩까지 해 준다
const state = url.searchParams.get("state");
const codeVerifier = sessionStorage.getItem("pkce_verifier");

if (!code || !codeVerifier || state !== sessionStorage.getItem("oauth_state")) {
  // 로그인 화면으로 돌려보낸다
}
sessionStorage.removeItem("pkce_verifier");
sessionStorage.removeItem("oauth_state");

const res = await fetch(`${API}/auth/google`, {
  method: "POST",
  credentials: "include", // 이게 없으면 Refresh 쿠키가 저장되지 않는다
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ code, codeVerifier, redirectUri: `${window.location.origin}/auth/callback` }),
});
```

- `redirectUri` 는 **인가 요청 때 쓴 값과 글자 하나까지 같아야** 한다. 서버 허용 목록(`GOOGLE_ALLOWED_REDIRECT_URIS`)에도 있어야 한다. 로컬 기본값은 `http://localhost:5173/auth/callback`.
- `code` 는 한 번만 쓸 수 있다. React StrictMode 개발 모드에서 effect 가 두 번 돌면 두 번째 호출이 `AUTH_GOOGLE_FAILED` 가 된다. 한 번만 부르도록 막는다.
- 처음 로그인하면 가입되고, 표시 이름은 Google 프로필 이름(최대 40자)으로 채워진다. 이후 로그인에서는 덮어쓰지 않는다.

---

## 3. 토큰 보관

| | Access 토큰 | Refresh 토큰 |
|---|---|---|
| 형태 | JWT 문자열 | 서버가 만든 무작위 문자열 |
| 받는 곳 | 응답 본문 `accessToken` | `Set-Cookie: refresh_token` (HttpOnly) |
| 유효 기간 | 30분 | 14일 |
| 프론트가 할 일 | **메모리 변수**에 둔다. 요청마다 `Authorization: Bearer <값>` | **아무것도 안 한다.** 자바스크립트로 읽을 수 없고, `/auth/*` 요청에 브라우저가 자동으로 싣는다 |

- 🟡 **Access 토큰은 `localStorage` 에 두지 않는 것을 권장한다.** 화면에 악성 스크립트가 끼면(XSS) `localStorage` 는 그대로 읽힌다. 메모리에만 두면 새로고침 때 사라지는데, 그때는 아래처럼 Refresh 쿠키로 되살린다.
- **앱이 처음 켜질 때** `POST /auth/refresh` 를 한 번 불러 본다. 200 이면 로그인 상태(`authenticated`), 401 이면 `unauthenticated`. 그동안은 `loading`. 1차의 `INITIAL_SESSION` 자리다.
- Refresh 쿠키는 `Path=/auth` 라서 `/auth/*` 요청에만 실린다. 다른 API 요청에는 실리지 않는다.

---

## 4. 토큰 재발급과 ⚠️ "한 번만" 규칙

Access 토큰이 만료되면 API 가 `401` 을 준다. 그때 `POST /auth/refresh` 를 부르면 새 Access 토큰과 **새 Refresh 쿠키**를 받는다. Refresh 토큰은 **한 번 쓰면 폐기**된다.

> ⚠️ **폐기된 Refresh 토큰이 다시 오면, 서버는 토큰 도난으로 보고 그 사용자의 모든 기기를 로그아웃시킨다.**
> 그래서 프론트는 **재발급 요청을 동시에 두 번 보내면 안 된다.** 화면 하나에서 API 5개가 동시에 401 을 받아도 `/auth/refresh` 는 **한 번만** 부르고, 나머지는 그 결과를 기다려야 한다.
> **탭이 여러 개**일 때도 같다. 두 탭이 동시에 재발급하면 늦은 쪽이 이미 쓴 토큰을 보내게 된다.

### 예시: 한 번만 재발급하는 fetch 래퍼

```ts
// src/lib/api.ts
let accessToken: string | null = null;
let refreshing: Promise<boolean> | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

/** 탭 안에서도, 탭끼리도 재발급을 한 번에 하나만 한다. */
function refreshOnce(): Promise<boolean> {
  if (!refreshing) {
    refreshing = navigator.locks
      .request("ybsy-auth-refresh", async () => {
        // 다른 탭이 락을 먼저 잡고 재발급했다면, 브라우저 쿠키는 이미 새 토큰이다.
        // 그래도 여기서 한 번 더 부르는 것은 안전하다 (새 쿠키로 새 토큰을 받는다).
        const res = await fetch(`${API}/auth/refresh`, { method: "POST", credentials: "include" });
        if (!res.ok) {
          setAccessToken(null);
          return false;
        }
        const body = await res.json();
        setAccessToken(body.accessToken);
        return true;
      })
      .finally(() => {
        refreshing = null;
      });
  }
  return refreshing;
}

export async function api(path: string, init: RequestInit = {}): Promise<Response> {
  const send = () =>
    fetch(`${API}${path}`, {
      ...init,
      headers: { ...init.headers, ...(accessToken ? { Authorization: `Bearer ${accessToken}` } : {}) },
    });

  let res = await send();
  if (res.status === 401 && (await refreshOnce())) {
    res = await send(); // 새 토큰으로 딱 한 번만 다시 보낸다
  }
  if (res.status === 401) {
    // 재발급도 실패 → 로그인 화면으로 (returnTo 기억)
  }
  return res;
}
```

- `navigator.locks`(Web Locks API)는 같은 사이트의 **모든 탭**에서 이름이 같은 락을 하나씩만 잡게 해 준다. 탭 안 중복은 `refreshing` 변수가, 탭 사이 중복은 락이 막는다.
- `/auth/refresh` 자체가 401 이면 다시 재발급을 시도하지 않는다(무한 반복 방지).

---

## 5. 로그아웃

```ts
await fetch(`${API}/auth/logout`, { method: "POST", credentials: "include" }); // 항상 204
setAccessToken(null);
queryClient.clear(); // 1차와 같이: 다른 계정 데이터가 화면에 남지 않게 (FR-01-9)
```

- 서버는 **이 기기**의 Refresh 토큰만 지우고 쿠키 삭제(`Max-Age=0`)를 보낸다. 다른 기기는 로그인 유지.
- Access 토큰은 서버에서 지울 수 없다. 남은 시간(최대 30분) 뒤에 저절로 만료되므로 **프론트가 버리는 것**이 로그아웃이다.

---

## 6. 내 정보 (`/me`)

### `GET /me` → 200

```json
{
  "id": 42,
  "email": "me@gmail.com",
  "displayName": "박승수",
  "privacyAgreedAt": null,
  "demo": false,
  "onboardingCompleted": false
}
```

### `PATCH /me` → 200 (바뀐 내 정보)

보낸 칸만 바뀐다. 칸을 빼거나 `null` 이면 그대로다.

| 칸 | 규칙 |
|---|---|
| `displayName` | 40자 이하. 앞뒤 공백은 서버가 지운다. `""` 를 보내면 이름이 지워진다 |
| `privacyAgreed` | `true` 만 보낼 수 있다(`false` → 400). **시각은 서버가 정하고 처음 한 번만 기록**한다 |

```ts
// 1차: update({ privacy_agreed_at: new Date().toISOString() })
await api("/me", {
  method: "PATCH",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ privacyAgreed: true }),
});
```

### `DELETE /me` → 204

모든 데이터를 바로 지운다. 데모 계정은 `403 USER_DEMO_ACCOUNT_CANNOT_DELETE`. 성공하면 프론트는 5장 로그아웃 뒤처리(토큰 버리기, 캐시 비우기)를 한다.

### 온보딩 판단과 저장

**`GET /me` 의 `onboardingCompleted` 하나만 보면 된다.** `false` 면 `/onboarding` 으로 보낸다.
서버가 1차의 `isOnboardingDone` 과 같은 규칙으로 정한다: 개인정보 동의 + 지금 학기의 개강일 + 요일별 시간. 새 학기로 바꾸면 다시 `false` 가 될 수 있다.

처음 온보딩은 두 번 부른다. 둘 중 하나만 성공하면 `onboardingCompleted` 가 `false` 로 남아 온보딩으로 돌아오므로, 다시 저장하면 된다.
이미 동의한 사용자(`privacyAgreedAt` 이 있음)가 새 학기를 설정할 때는 1번만 성공해도 `true` 가 된다. 2번은 부르지 않아도 된다.

1. `PUT /semesters/current` : 학기 설정 (개강일, 시험 주차, 공부 성향, `monHours`~`sunHours`)
2. `PATCH /me` : `{ "privacyAgreed": true }`. 응답의 `onboardingCompleted` 가 `true` 면 끝

### 개인정보 동의 화면과 방침

동의는 두 종류이고 서로 대신하지 못한다.

| | Google 동의 화면 | 학기예보 온보딩 동의 |
|---|---|---|
| 뜻 | Google 이 이메일·이름을 학기예보에 넘겨도 된다 | 학기예보가 그 정보를 저장하고 써도 된다 |
| 기록 | Google 이 한다 (사용자에게 안내 메일이 갈 수 있다) | `PATCH /me` 의 `privacyAgreed` → `privacyAgreedAt` |

- 1차의 화면을 유지한다: 로그인 화면의 방침 링크, 온보딩의 **[필수] 동의 체크박스**와 "내용 보기", `/privacy` 페이지.
- `privacyAgreed: true` 는 **사용자가 체크박스를 직접 체크했을 때만** 보낸다. 로그인했다고 자동으로 보내지 않는다.

`/privacy` 내용은 새 서버에 맞게 고쳐야 한다. 최종 문구는 팀이 확정하고, 외부 사용자를 받기 전에 끝낸다. 🟡

| 고칠 곳 | 1차 | 바꿀 내용 |
|---|---|---|
| 수집 항목 | Google 이메일, 이름 | Google 계정 식별 번호(`sub`) 추가 |
| 처리 위탁 | Supabase (저장·로그인) | 실제로 배포할 서버·DB 업체 |
| AI 추천 | 언급 없음 | 사용자가 입력한 내용을 AI 업체로 보내면 추가 |
| 문의처 | "팀 확정 후 안내" | 실제 연락처 |
| 시행일 | 2026년 10월 20일 | 새 방침 공개일 |

---

## 7. 환경변수 (프론트)

| 이름 | 예시 | 설명 |
|---|---|---|
| `VITE_API_BASE_URL` | `http://localhost:8080` | 서버 주소 |
| `VITE_GOOGLE_CLIENT_ID` | `xxxx.apps.googleusercontent.com` | 서버의 `GOOGLE_CLIENT_ID` 와 **같은 값**. 공개돼도 된다. **client secret 은 프론트에 두지 않는다** |

Google Cloud Console 의 OAuth 클라이언트(웹)에 등록할 값:

- 승인된 자바스크립트 원본: `http://localhost:5173` (+ 운영 프론트 주소)
- 승인된 리디렉션 URI: `http://localhost:5173/auth/callback` (+ 운영 프론트 주소)

---

## 8. 오류 코드

모든 오류는 이 모양이다. 화면 분기는 `code` 로 한다(`message` 는 바뀔 수 있다).

```json
{ "code": "INVALID_INPUT", "message": "입력값이 올바르지 않습니다.",
  "fieldErrors": [ { "field": "displayName", "reason": "크기가 0에서 40 사이여야 합니다" } ] }
```

| code | HTTP | 언제 | 프론트 처리 예 |
|---|---|---|---|
| `UNAUTHORIZED` | 401 | Access 토큰이 없거나 만료·위조 | `/auth/refresh` 한 번 → 실패 시 로그인 화면 |
| `AUTH_REFRESH_TOKEN_INVALID` | 401 | Refresh 쿠키가 없음·만료·폐기 | 로그인 화면 |
| `AUTH_GOOGLE_FAILED` | 401 | 코드가 틀림·만료·재사용, id_token 검증 실패 | "다시 시도해 주세요" + 로그인 화면 |
| `AUTH_REDIRECT_URI_NOT_ALLOWED` | 400 | `redirectUri` 가 허용 목록에 없음 | 설정 오류 (개발 중에만 나와야 함) |
| `AUTH_GOOGLE_EMAIL_NOT_VERIFIED` | 403 | 이메일 인증 안 된 Google 계정 | 안내 문구 |
| `AUTH_EMAIL_ALREADY_USED` | 409 | 같은 이메일을 다른 Google 계정이 이미 사용 | 안내 문구 |
| `AUTH_GOOGLE_UNAVAILABLE` | 502 | 서버가 Google 과 통신 실패 | "잠시 후 다시 시도" |
| `USER_DEMO_ACCOUNT_CANNOT_DELETE` | 403 | 데모 계정 탈퇴 (1차 `P0040`) | 1차와 같은 안내 |
| `INVALID_INPUT` | 400 | 입력 검증 실패. `fieldErrors` 에 칸별 이유 | 칸 옆에 표시 |
| `NOT_FOUND` | 404 | 탈퇴 직후 남은 토큰으로 `/me` 등 | 로그아웃 처리 |

---

## 9. ⚠️ 배포할 때: 쿠키가 실리는 조건

Refresh 쿠키는 브라우저가 "같은 사이트"로 볼 때만 문제없이 오간다.

- **로컬**: `localhost:5173` ↔ `localhost:8080` 은 같은 사이트다. 서버 기본값 `SameSite=Lax` 로 동작한다.
- **운영**: 프론트(예: `ybsy.vercel.app`)와 서버가 **완전히 다른 도메인**이면, Safari 등은 다른 사이트 쿠키를 막는다. `SameSite=None` 으로 바꿔도 로그인 유지가 깨질 수 있다.
- 🟡 해결 후보
  1. 프론트·서버를 같은 도메인 아래에 둔다 (`ybsy.xxx` + `api.ybsy.xxx`)
  2. Vercel `rewrites` 로 프론트 도메인의 `/api/*` 를 서버로 넘긴다. 브라우저 입장에서는 같은 사이트가 된다.

---

## 10. 같이 정할 것 🟡

| # | 정할 것 | 서버 제안 | 관련 |
|---|---|---|---|
| 1 | Access 토큰 보관 위치 | 메모리 + 앱 시작 시 `/auth/refresh` | 3장 |
| 2 | 재발급 중복 막기 | 4장 예시(`refreshing` 변수 + `navigator.locks`) | 4장 |
| 3 | 운영 배포 도메인 구성 | Vercel rewrites 또는 같은 도메인 | 9장 |
| 4 | 온보딩 저장 방식 | `PUT /semesters/current` + `PATCH /me` 두 번, 판단은 `onboardingCompleted` | 6장 |
| 5 | 데모 로그인 호출 방식 | `POST /auth/demo` (local·dev 전용, 다음 PR) | — |
| 6 | 개인정보처리방침 새 문구 | 6장 표의 다섯 곳 수정 | 6장 |
