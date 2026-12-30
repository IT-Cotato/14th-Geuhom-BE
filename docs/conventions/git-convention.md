# Git 컨벤션

## 형식

| 구분 | 형식 | 예시 |
| --- | --- | --- |
| Branch | `{type}/#{이슈번호}-{작업내용}` (영문 소문자·하이픈) | `feat/#12-ticket-create` |
| Commit | `type: 제목` (한글, 마침표 없음) | `feat: 티켓 생성 API 구현` |
| PR | `[Type/#이슈번호] 설명` | `[Feat/#12] 티켓 생성 API 구현` |

type: `feat` 기능 · `fix` 버그 · `refactor` 구조 개선 · `docs` 문서 · `test` 테스트 · `chore` 설정·의존성 · `init` 초기 세팅

## 브랜치 전략

- `main`: 배포. 배포 시점에만 `develop`에서 PR로 합친다.
- `develop`: 개발 통합. 작업 브랜치는 `develop`에서 따고 PR로 합친다.

## 작업 순서

이슈 생성 → 브랜치 생성 → 작업 → PR → 리뷰 → 병합. 진행 상황은 노션 API 명세서의 진행 상태(시작 전·진행 중·완료)로 공유한다.

## 병합

- Squash and Merge, 병합 후 작업 브랜치 삭제
- `main`, `develop` 직접 push 금지
- 충돌은 PR 작성자가 해결
- 병합 조건: CI(빌드·테스트) 통과 + CodeRabbit 리뷰 완료 + 리뷰 댓글 모두 해결(Resolve). 팀원 승인은 필수가 아니다
- CodeRabbit 리뷰는 자동으로 시작되지 않는다. 첫 리뷰는 CodeRabbit 댓글의 `Trigger review`를 누르고, 새로 push한 뒤에는 `@coderabbitai review`를 댓글로 요청한다. 요청하지 않아도 체크는 통과로 처리되니 주의한다
- 이슈 1개당 PR 1개

## 코드 리뷰 태그 (CodeRabbit)

| 태그 | 의미 |
| --- | --- |
| P1 | 머지 전 필수 수정. 고치지 않으면 이유를 코멘트로 남긴다 |
| P2 | 선택 |
| Q | 질문 (답변 필요) |
| Nit | 사소한 의견 |
