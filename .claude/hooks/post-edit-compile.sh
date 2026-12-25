#!/bin/bash
# PostToolUse hook: server/ .java 또는 cli/ .ts 파일 수정 시 컴파일/타입 검사

set -e

INPUT=$(cat)
FILE_PATH=$(echo "$INPUT" | jq -er '.tool_input.file_path // ""' 2>/dev/null) || FILE_PATH=""

# server/ 아래의 .java 파일인 경우
if [[ "$FILE_PATH" =~ ^.*/server/.*\.java$ ]] || [[ "$FILE_PATH" =~ ^server/.*\.java$ ]]; then
  cd "${CLAUDE_PROJECT_DIR}/server"
  if ! ./gradlew compileJava compileTestJava -q 2>&1; then
    echo "컴파일 실패: $FILE_PATH 파일 수정 후 컴파일 오류가 발생했습니다." >&2
    exit 2
  fi
  exit 0
fi

# cli/ 아래의 .ts 파일인 경우
if [[ "$FILE_PATH" =~ ^.*/cli/.*\.ts$ ]] || [[ "$FILE_PATH" =~ ^cli/.*\.ts$ ]]; then
  cd "${CLAUDE_PROJECT_DIR}/cli"
  if ! npx tsc --noEmit 2>&1; then
    echo "타입 검사 실패: $FILE_PATH 파일 수정 후 타입 오류가 발생했습니다." >&2
    exit 2
  fi
  exit 0
fi

exit 0
