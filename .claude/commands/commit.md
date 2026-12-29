---
description: 변경 사항을 팀 컨벤션에 맞는 커밋으로 나눠 만든다
argument-hint: "[추가 설명 (선택)]"
allowed-tools: Bash(git status:*), Bash(git diff:*), Bash(git add:*), Bash(git commit:*), Bash(git log:*)
---

현재 변경 사항으로 커밋을 만든다. 추가 설명: $ARGUMENTS

1. `git status`와 `git diff`로 변경 내용을 확인한다.
2. 성격이 다른 변경(기능, 설정, 테스트 등)이 섞여 있으면 커밋을 나눌 단위를 먼저 제안한다.
3. 커밋 메시지는 `type: 제목` 형식으로, 제목은 한글 명사형이나 "~ 구현", "~ 수정"으로 끝내고 마침표를 쓰지 않는다.
   - type: feat 기능 · fix 버그 · refactor 구조 개선 · docs 문서 · test 테스트 · chore 설정·의존성 · init 초기 세팅
   - 예: `feat: 기록 작성 API 구현`
4. `.env`, 키 파일, `application-*.yml`의 비밀값이 포함돼 있으면 커밋하지 말고 알린다.
5. 커밋할 메시지와 파일 목록을 보여주고 확인을 받은 뒤 커밋한다. push는 하지 않는다.
