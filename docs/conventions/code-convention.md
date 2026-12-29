# 코드 컨벤션

## 패키지 구조

```
src/main/java/com/homerun/
├── global/          # 공통 코드
│   ├── config
│   ├── exception
│   ├── response
│   ├── security
│   └── util
├── infra/           # 외부 연동 (s3, oauth, kbo)
└── domain/          # user, game, record, ticket, stats, community
    └── {도메인}/
        ├── controller
        ├── service
        ├── repository
        ├── entity
        └── dto/ (request, response)
```

## 네이밍

| 대상 | 규칙 | 예시 |
| --- | --- | --- |
| 클래스 | PascalCase | `TicketService` |
| 메서드·변수 | camelCase | `findTicketById` |
| 상수 | UPPER_SNAKE_CASE | `DEFAULT_PAGE_SIZE` |
| 불리언 | is + 형용사 | `isLiked` |
| 요청 DTO | `{Entity}{Action}Request` | `TicketCreateRequest` |
| 응답 DTO | `{Entity}{Shape}Response` | `TicketDetailResponse` |
| DB 테이블·컬럼 | snake_case | `ticket_elements`, `created_at` |
| 테스트 | 메서드는 영문, 설명은 `@DisplayName` 한글 | `@DisplayName("티켓을 생성한다")` |

## 코드 작성 규칙

| 구분 | 규칙 |
| --- | --- |
| 계층 | Controller → Service → Repository 한 방향으로만 호출 |
| 도메인 간 호출 | 다른 도메인은 Service를 통해서만 호출 |
| Entity | 밖으로 내보내지 않고 DTO(record)로만 주고받음, 생성은 정적 팩토리 메서드 |
| 예외 | `BusinessException` · `ErrorCode` enum으로 통일 |
| 금지 | Setter, `@Data`, `System.out.println`, 주석 처리된 코드, 미사용 import |
| API | `/api/v1`로 시작, 복수 명사·kebab-case, 공통 응답 `{ code, message, data }`, 삭제·좋아요는 204 |
| 스키마 변경 | Flyway 마이그레이션 파일로만 한다 (`ddl-auto`는 `validate`) |

## 공통 영역

Entity·DB 스키마·API 명세·공통 코드(`global/`)를 바꾸기 전에 팀에 알리고 합의한다. 명세와 ERD가 어긋나면 진행하지 않고 먼저 말한다.
