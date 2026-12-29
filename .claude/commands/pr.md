---
description: 현재 브랜치로 develop 대상 PR을 만든다
argument-hint: "[리뷰어에게 남길 말 (선택)]"
allowed-tools: Bash(git fetch origin develop), Bash(git status:*), Bash(git log:*), Bash(git diff:*), Bash(git branch:*), Bash(git push:*), Bash(gh pr create:*), Bash(./gradlew build:*)
---

현재 브랜치로 PR을 만든다. 리뷰어에게 남길 말: $ARGUMENTS

1. 브랜치 이름이 `{type}/#{이슈번호}-{작업내용}` 형식인지 확인하고, 이슈 번호와 type을 꺼낸다. 형식이 다르면 멈추고 알린다.
2. `./gradlew build`를 실행한다. 실패하면 PR을 만들지 말고 원인을 보고한다.
3. `git fetch origin develop` 후 `git log origin/develop..HEAD`와 `git diff origin/develop...HEAD`로 이번 PR의 변경을 파악한다.
4. 제목은 `[Type/#이슈번호] 설명` 형식으로 쓴다. Type은 첫 글자만 대문자 (예: `[Feat/#12] 티켓 생성 API 구현`).
5. 본문은 `.github/PULL_REQUEST_TEMPLATE.md`의 항목을 모두 채운다.
   - 연관된 이슈: `close #이슈번호`
   - 작업 내용: 변경을 기능 단위 bullet로 요약
   - 리뷰 요구사항: $ARGUMENTS가 있으면 넣고, 없으면 "해당 없음"
   - 기술 선택 및 대안: 새 라이브러리나 설계 선택이 있으면 이유를, 없으면 "해당 없음"
6. `global/`, Entity, Flyway 마이그레이션, API 명세가 바뀌었으면 본문 맨 위에 "공통 영역 변경"으로 표시한다.
7. 제목과 본문을 보여주고 확인을 받은 뒤 push하고 `gh pr create --base develop`로 만든다.
