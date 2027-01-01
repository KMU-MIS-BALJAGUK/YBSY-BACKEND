# 배포 가이드

서버 한 대에서 Docker로 세 가지를 함께 실행한다. 설정은 [`deploy/compose.yml`](../deploy/compose.yml)에 있다.

```
인터넷 ──443(HTTPS)──▶ Caddy ──▶ 서버(8080) ──▶ MySQL(3306)
                      인증서 자동    밖에서 접속 불가    밖에서 접속 불가
```

## 1. 미리 준비할 것

| 준비 | 확인 |
|---|---|
| 서버 | Ubuntu 24.04, 메모리 4GB, 고정 IP |
| 방화벽 | 들어오는 80, 443 허용. **3306과 8080은 열지 않는다** |
| 도메인 | `api.도메인`의 A 레코드가 서버 IP를 가리킴 |
| Google 로그인 | OAuth 클라이언트에 운영 프론트의 콜백 주소 등록 |

도메인이 서버를 가리키기 전에 실행하면 인증서 발급이 실패한다. 계속 실패하면 발급이 한동안 막힐 수 있으니 도메인부터 연결한다.

## 2. 처음 배포

서버에 접속해서 실행한다.

```bash
# Docker 설치
curl -fsSL https://get.docker.com | sudo sh

# 코드 받기
git clone https://github.com/KMU-MIS-BALJAGUK/YBSY-BACKEND.git
cd YBSY-BACKEND

# 환경변수 채우기 (설명은 파일 안에 있다)
cp deploy/.env.example deploy/.env
chmod 600 deploy/.env
nano deploy/.env

# 실행: 이미지를 만들고, 세 개가 모두 정상일 때까지 기다린다
sudo docker compose -f deploy/compose.yml up -d --build --wait
```

내 컴퓨터에서 `https://api.도메인/actuator/health`를 열어 `"status":"UP"`이 보이면 끝이다. 인증서 발급에 1분쯤 걸릴 수 있다.

## 3. 새 버전 배포

```bash
git pull
sudo docker compose -f deploy/compose.yml up -d --build --wait
```

서버가 다시 켜지는 동안 잠깐 접속이 끊긴다. DB 변경(Flyway)은 서버가 켜질 때 자동으로 적용된다.

> **마이그레이션 순서 주의**: 운영은 이미 적용된 것보다 버전이 이른 SQL 파일이 나중에 들어오면 서버가 뜨지 않는다(`local`만 허용). 배포하기 전에 새 파일의 버전이 운영에 마지막으로 적용된 버전보다 늦은지 확인한다.

## 4. 자주 쓰는 명령

`sudo docker compose -f deploy/compose.yml` 뒤에 붙인다.

| 명령 | 하는 일 |
|---|---|
| `ps` | 상태 보기 |
| `logs -f app` | 서버 로그 보기 (`caddy`, `mysql`도 가능) |
| `restart app` | 서버만 다시 켜기 |
| `down` | 모두 끄기. 데이터는 남는다 |

**`down -v`는 쓰지 않는다.** DB 데이터와 인증서가 모두 지워진다.

`.env`를 고친 뒤에는 `restart`가 아니라 `up -d`를 해야 새 값이 적용된다.

## 5. 안 될 때

| 증상 | 확인할 것 |
|---|---|
| `deploy/.env 에 ... 설정하세요` | `.env`에 빠진 값 |
| 주소가 안 열림 | 방화벽 80·443, 도메인의 A 레코드, `logs caddy` |
| `app`이 계속 다시 켜짐 | `logs app`. DB 비밀번호나 마이그레이션 오류가 많다 |
| 프론트에서 CORS 오류 | `CORS_ALLOWED_ORIGINS`가 프론트 주소와 똑같은지(끝에 `/` 없음) |

## 아직 없는 것

자동 배포(CD)와 DB 백업은 별도 이슈로 추가한다. 백업이 생기기 전에는 서버를 지우면 데이터도 사라진다.
