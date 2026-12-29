# CLAUDE.md

그날의 홈런 백엔드 (KBO 직관·집관 기록 앱). 이 파일은 Claude Code가 작업 전에 읽는 규칙입니다.
자세한 규칙은 `docs/conventions/`, 기술 선택·설계 기록은 `docs/plans/`에 있습니다. API 명세의 정본은 노션입니다.

## 기술 스택

Java 21, Spring Boot 3, Spring Data JPA (+ QueryDSL), MySQL 8, Redis, Spring Security + JWT,
AWS S3 (Presigned URL), Swagger (springdoc 2.x), Flyway, Docker, GitHub Actions

## 자주 쓰는 명령

```bash
docker compose up -d          # 로컬 MySQL, Redis 실행
./gradlew bootRun --args='--spring.profiles.active=local'
./gradlew test                # 테스트
./gradlew build               # PR 전 반드시 통과
```

## 패키지 구조

```
src/main/java/com/homerun/
├── global/   config, exception, response, security, util
├── infra/    외부 연동 (s3, oauth, kbo)
└── domain/   user, game, record, ticket, stats, community
    └── {도메인}/ controller, service, repository, entity, dto/(request, response)
```

## 반드시 지킬 것

- 호출 방향은 Controller → Service → Repository 한 방향. 다른 도메인은 그 도메인의 Service로만 호출한다.
- Entity는 컨트롤러 밖으로 내보내지 않는다. 요청·응답은 DTO(Java record)로만 주고받는다.
- Entity 생성은 정적 팩토리 메서드로 한다. Setter, `@Data`, `System.out.println`, 주석 처리된 코드, 미사용 import 금지.
- 예외는 `BusinessException` + `ErrorCode` enum으로만 던진다. 새 에러는 해당 도메인 ErrorCode에 추가한다.
- API는 `/api/v1`로 시작, 복수 명사, kebab-case. 응답은 공통 형식 `{ code, message, data }`. 삭제·좋아요는 204.
- 네이밍: 요청 DTO `{Entity}{Action}Request`, 응답 DTO `{Entity}{Shape}Response`, 불리언 `is + 형용사`, DB는 snake_case.
- 테스트 메서드 이름은 영문, 설명은 `@DisplayName` 한글.
- 스키마 변경은 Flyway 마이그레이션 파일로만 한다 (`ddl-auto`는 `validate`).

## 먼저 물어볼 것

아래를 바꾸기 전에는 코드를 고치지 말고 변경 내용을 먼저 설명하고 확인을 받는다. 팀 합의가 필요한 영역이다.

- `global/` 아래 공통 코드 (응답 형식, 예외 처리, 보안 설정)
- Entity, DB 스키마, Flyway 마이그레이션
- API 명세(URL, 요청·응답 필드)와 노션 명세·ERD가 어긋나는 부분
- `build.gradle` 의존성 추가

## Git

- 브랜치: `{type}/#{이슈번호}-{작업내용}` (예: `feat/#12-ticket-create`), `develop`에서 딴다.
- 커밋: `type: 제목` (한글, 마침표 없음). type은 feat, fix, refactor, docs, test, chore, init.
- PR 제목: `[Type/#이슈번호] 설명`, 본문은 `.github/PULL_REQUEST_TEMPLATE.md` 형식.
- `main`, `develop`에 직접 push 하지 않는다. 커밋과 push는 요청받았을 때만 한다.
