---
description: 작업 내용을 받아 이슈를 만들고 브랜치 이름을 제안한다
argument-hint: "<작업 내용>"
allowed-tools: Bash(gh issue create:*), Bash(git checkout:*), Bash(git switch:*), Bash(git pull:*)
---

작업 내용: $ARGUMENTS

1. 작업 성격에 맞는 템플릿을 고른다: 기능은 `.github/ISSUE_TEMPLATE/feature.md`, 버그는 `bug.md`, 설정·문서·리팩터링은 `chore.md`.
2. 제목은 `[Feat] 기록 작성 API 구현`처럼 템플릿 접두사를 붙이고, 본문의 할 일을 체크리스트로 채운다.
3. 이슈 내용을 보여주고 확인을 받은 뒤 `gh issue create`로 만든다.
4. 만든 이슈 번호로 브랜치 이름을 `{type}/#{이슈번호}-{영문-소문자-하이픈}` 형식으로 제안한다 (예: `feat/#12-record-create`).
5. 사용자가 원하면 `develop`을 최신으로 받은 뒤 그 브랜치를 만든다.
