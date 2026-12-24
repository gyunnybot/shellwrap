#!/bin/bash
# PreToolUse hook: 위험한 명령 차단

INPUT=$(cat)
COMMAND=$(echo "$INPUT" | jq -er '.tool_input.command // ""' 2>/dev/null) || COMMAND=""

# 명령이 비어있으면 통과
if [[ -z "$COMMAND" ]]; then
  exit 0
fi

# 소문자로 변환 (SQL 검사용)
COMMAND_LOWER=$(echo "$COMMAND" | tr '[:upper:]' '[:lower:]')

# 1. rm -rf로 위험한 경로 삭제
if echo "$COMMAND" | grep -qE 'rm\s+(-[a-zA-Z]*r[a-zA-Z]*f|(-[a-zA-Z]*f[a-zA-Z]*r)|-rf|-fr)\s'; then
  # 위험한 경로 패턴
  if echo "$COMMAND" | grep -qE 'rm\s+(-[a-zA-Z]*r[a-zA-Z]*f|-rf|-fr)\s+(/|~|\$HOME|"?\$HOME"?)\s*$'; then
    echo "차단: 루트(/), 홈(~, \$HOME) 디렉토리 삭제는 허용되지 않습니다." >&2
    exit 2
  fi
  if echo "$COMMAND" | grep -qE 'rm\s+(-[a-zA-Z]*r[a-zA-Z]*f|-rf|-fr)\s+\./?$'; then
    echo "차단: 현재 디렉토리(.) 전체 삭제는 허용되지 않습니다." >&2
    exit 2
  fi
  if echo "$COMMAND" | grep -qE 'rm\s+(-[a-zA-Z]*r[a-zA-Z]*f|-rf|-fr)\s+(\.\./?)?docs/?'; then
    echo "차단: docs/ 디렉토리 삭제는 허용되지 않습니다." >&2
    exit 2
  fi
fi

# 2. git push --force (--force-with-lease 포함)
if echo "$COMMAND" | grep -qE 'git\s+push\s+.*(--force|--force-with-lease|-f\s|-f$)'; then
  echo "차단: git push --force는 허용되지 않습니다. 일반 push를 사용하세요." >&2
  exit 2
fi

# 3. git reset --hard
if echo "$COMMAND" | grep -qE 'git\s+reset\s+--hard'; then
  echo "차단: git reset --hard는 허용되지 않습니다. 변경 사항을 잃을 수 있습니다." >&2
  exit 2
fi

# 4. SQL DROP DATABASE, DROP TABLE, TRUNCATE
if echo "$COMMAND_LOWER" | grep -qE '(drop\s+database|drop\s+table|truncate\s+table|truncate\s)'; then
  echo "차단: DROP DATABASE, DROP TABLE, TRUNCATE 명령은 허용되지 않습니다." >&2
  exit 2
fi

# 5. docker rm shellwrap-mysql
if echo "$COMMAND" | grep -qE 'docker\s+(rm|volume\s+rm)\s+.*shellwrap-mysql'; then
  echo "차단: shellwrap-mysql 컨테이너/볼륨 삭제는 허용되지 않습니다." >&2
  exit 2
fi

# 그 외 명령은 통과
exit 0
