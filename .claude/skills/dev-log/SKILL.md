---
name: dev-log
description: 오늘 날짜의 개발 일지를 작성합니다. git log와 작업 내용을 바탕으로 docs/devlog/YYYY-MM-DD.md 파일을 생성합니다.
disable-model-invocation: true
---

# 개발 일지 작성

오늘 날짜의 개발 일지를 작성합니다.

## 절차

1. 오늘 날짜를 `YYYY-MM-DD` 형식으로 구합니다.
2. `docs/devlog/` 디렉토리가 없으면 생성합니다.
3. 오늘의 git log를 확인합니다: `git log --oneline --since="00:00" --until="23:59"`
4. `docs/devlog/YYYY-MM-DD.md` 파일이 이미 있으면 내용을 **추가**합니다. 덮어쓰지 않습니다.
5. 아래 형식으로 일지를 작성합니다:

```markdown
# 개발 일지 YYYY-MM-DD

## 오늘 한 일
- (git log와 이번 작업 내용을 바탕으로 작성)

## 설계 결정과 이유
- (내린 설계 결정과 그 이유)

## 막혔던 점과 해결 방법
- (겪었던 문제와 해결 과정)

## 내일 할 일
- (docs/planning.md의 11일 일정 표 기준)
```

6. 작성이 끝나면 파일 경로를 알려줍니다.
