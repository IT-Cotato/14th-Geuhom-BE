# 그날의 홈런 Backend

KBO 경기를 직관·집관한 날을 캘린더에 기록하고, 티켓으로 꾸미고, 승률을 확인하고, 팬들과 이야기하는 앱의 백엔드 서버입니다.

## 주요 기능

| 기능 | 설명 |
| --- | --- |
| 회원가입·로그인 | 이메일 가입, 카카오·구글 로그인, JWT |
| 캘린더 기록 | 하루 1기록. 사진·한줄 감상·스티커·경기 결과 중 하나를 캘린더에 표시 |
| 경기 데이터 수집 | KBO 경기 일정·결과를 매일 자동 수집 (`@Scheduled`) |
| 커스텀 티켓 | 기록한 경기로 구단 템플릿 티켓 제작 |
| 승률 통계 | 직관·집관 승률, 상대 전적 |
| 커뮤니티 | 팀별·KBO 게시판, 인기글, 댓글 |

## 기술 스택

Java 21 · Spring Boot 3 · Spring Data JPA · QueryDSL · MySQL 8 · Redis · Spring Security · JWT · AWS EC2 · S3 · Docker · GitHub Actions · Swagger

## 로컬 실행

```bash
cp .env.example .env              # 비밀번호, 포트, JWT 키 채우기
docker compose up -d              # MySQL, Redis, Mailpit
./gradlew bootRun --args='--spring.profiles.active=local'
```

- 테스트(`./gradlew test`)도 위 MySQL, Redis가 떠 있어야 한다. `homerun_test` DB는 자동으로 만들어진다.
- Swagger: http://localhost:8080/swagger-ui/index.html
- 테스트 계정(로컬 전용, 비밀번호 `homerun2026`): `test@homerun.com`은 온보딩 완료, `new@homerun.com`은 온보딩 전
- 로컬에서 보낸 인증번호 메일은 Mailpit(http://localhost:8025)에서 확인한다
- 로그인 응답의 `accessToken`을 Swagger의 Authorize에 넣으면 로그인이 필요한 API를 호출할 수 있다

## 로그인한 사용자 쓰기

```java
public ApiResponse<...> create(@AuthenticationPrincipal Long userId, ...)
```

새 API는 기본으로 로그인과 온보딩 완료가 필요하다. 예외가 필요하면 `SecurityConfig`에 주소를 추가한다.

## 프로젝트 구조

```
src/main/java/com/homerun/
├── global/   # config, exception, response, security, util
├── infra/    # 외부 연동 (s3, oauth, kbo)
└── domain/   # user, game, record, ticket, stats, community
```

## 문서

| 문서 | 위치 |
| --- | --- |
| API 명세 (정본) | 노션 'API 기본 명세서' |
| ERD | [ERDCloud](https://www.erdcloud.com/d/4BYK24Z7DDMM3gwnJ) |
| Git 컨벤션 | [docs/conventions/git-convention.md](docs/conventions/git-convention.md) |
| 코드 컨벤션 | [docs/conventions/code-convention.md](docs/conventions/code-convention.md) |
| 설계 기록 | [docs/plans/](docs/plans/) |
