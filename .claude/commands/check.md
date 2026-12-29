---
description: PR 전에 develop 대비 변경을 팀 코드 컨벤션으로 점검한다
allowed-tools: Bash(git fetch origin develop), Bash(git diff:*), Bash(git log:*), Bash(./gradlew build:*)
---

먼저 `git fetch origin develop`을 실행한다. `git diff origin/develop...HEAD`의 변경을 `CLAUDE.md`와 `docs/conventions/code-convention.md` 기준으로 점검한다. 코드는 고치지 말고 결과만 보고한다.

점검 항목:

- 계층: Controller → Service → Repository 한 방향인지, 다른 도메인의 Repository를 직접 부르지 않는지
- Entity: 밖으로 노출되지 않는지, Setter·`@Data`가 없는지, 생성이 정적 팩토리 메서드인지
- DTO: Java record인지, 이름이 `{Entity}{Action}Request` / `{Entity}{Shape}Response`인지
- 예외: `BusinessException` + `ErrorCode`로 던지는지
- API: `/api/v1`, 복수 명사, kebab-case, 공통 응답 형식, 삭제·좋아요는 204인지
- 금지: `System.out.println`, 주석 처리된 코드, 미사용 import
- 테스트: 메서드 이름 영문, `@DisplayName` 한글
- 비밀값: `.env`, 키 파일, `application-*.yml`의 비밀값이 포함되지 않았는지 (발견하면 값은 출력하지 않고 위치만 적는다)
- 공통 영역(`global/`, Entity, 마이그레이션) 변경 여부

결과는 CodeRabbit 태그로 분류한다: [P1] 머지 전 필수 수정 · [P2] 선택 · [Q] 질문 · [Nit] 사소한 의견. 파일과 줄 번호를 함께 적는다.
