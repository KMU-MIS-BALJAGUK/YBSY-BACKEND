# 이슈 · PR · 브랜치 · CI 가이드

## 이슈

- 작업은 이슈부터 만든다. 템플릿: 기능(`feature.yml`), 버그(`bug.yml`).
- 제목: `[도메인] 할 일` (예: `[auth] Google 로그인 API`). 명세서 기능 ID(FR-01-1 등)를 본문에 적는다.
- 하나의 이슈는 하나의 PR로 끝낼 수 있는 크기로 나눈다.

## 브랜치

- `main`: 항상 빌드·테스트가 통과하는 상태. 직접 push 금지, PR로만 머지.
- 작업 브랜치: `{종류}/#{이슈번호}-{짧은-설명}` (예: `feat/#3-google-login`, `fix/#12-plan-limit`)
- 종류: `feat` `fix` `refactor` `docs` `test` `chore`

## 커밋

- 형식: `{종류}: {무엇을} (#{이슈번호})` (예: `feat: Google id_token 검증 추가 (#3)`)
- 커밋 하나에는 한 가지 변경만 담는다. 빌드가 깨지는 중간 커밋은 PR 전에 정리한다.
- `.env`, 키 파일, `build/`, IDE 설정은 커밋하지 않는다(`.gitignore`).

## PR

- 템플릿(`pull_request_template.md`)을 채운다: 관련 이슈, 변경 내용, 테스트 방법, `docs/MIGRATION.md` 갱신 여부.
- 올리기 전 `./gradlew build` 통과를 확인한다. CI가 같은 명령을 실행한다.
- 승인: 백엔드 팀원 **아무나 1명**이 승인하고 CI(`build`)가 통과하면 머지할 수 있다. 파일 담당자(Code Owner) 승인은 필수가 아니다.
- GitHub은 작성자가 자기 PR을 승인할 수 없다. 내 PR은 다른 팀원 1명의 승인을 받는다.
- 저장소 Admin 권한이 있는 사람은 ruleset 우회(bypass)로 승인 없이 머지할 수 있다. 급할 때만 쓰고, 이때도 CI 통과는 확인한다.
- 다른 묶음 도메인을 건드리면 그 담당자에게 리뷰를 요청하는 것을 권장한다. `CODEOWNERS`는 리뷰 요청을 자동으로 보내는 용도다.
- API를 추가·변경하면 프론트 담당에게 PR 링크와 Swagger 경로를 공유한다.
- 머지 방식: Squash merge. 머지 후 작업 브랜치는 **삭제하지 않고 남겨 둔다.**
- 마이그레이션 파일은 날짜·시간 버전(`V202611261530__...`)이라 번호가 겹치지 않는다. 대신 같은 테이블을 건드리는 PR끼리는 머지 순서를 미리 정한다.

## CI / CD

- `.github/workflows/ci.yml`: PR과 `main` push마다 두 작업을 실행한다.
  - `build`: JDK 21로 `./gradlew build` (H2로 전체 테스트)
  - `docker`: Docker 이미지를 만들고 `prod` 프로필과 실제 MySQL로 서버가 뜨는지 확인 (Flyway SQL 오류도 여기서 잡힌다)
- 비밀 값이 필요한 워크플로는 GitHub Secrets만 사용하고, 로그에 출력하지 않는다.
- 배포는 아직 수동이다([`docs/DEPLOY.md`](../docs/DEPLOY.md)). 자동 배포(CD)는 별도 이슈로 추가한다.
