#!/bin/bash
# PostToolUse hook: server/ 아래 .java 파일 수정 시 컴파일 검사

set -e

INPUT=$(cat)
FILE_PATH=$(echo "$INPUT" | jq -er '.tool_input.file_path // ""' 2>/dev/null) || FILE_PATH=""

# server/ 아래의 .java 파일이 아니면 통과
if [[ ! "$FILE_PATH" =~ ^.*/server/.*\.java$ ]] && [[ ! "$FILE_PATH" =~ ^server/.*\.java$ ]]; then
  exit 0
fi

# 컴파일 검사 실행
cd "${CLAUDE_PROJECT_DIR}/server"
if ! ./gradlew compileJava compileTestJava -q 2>&1; then
  echo "컴파일 실패: $FILE_PATH 파일 수정 후 컴파일 오류가 발생했습니다." >&2
  exit 2
fi

exit 0
