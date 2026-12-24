#!/bin/bash
# PreToolUse hook: git commit 시 비밀 정보 유출 방지

INPUT=$(cat)
COMMAND=$(echo "$INPUT" | jq -er '.tool_input.command // ""' 2>/dev/null) || COMMAND=""

# git commit이 아니면 통과
if ! echo "$COMMAND" | grep -qE '^\s*git\s+commit'; then
  exit 0
fi

cd "${CLAUDE_PROJECT_DIR}"

# 1. .env 또는 *.local.yml 파일이 staged 되어 있는지 확인
STAGED_FILES=$(git diff --cached --name-only 2>/dev/null)
if echo "$STAGED_FILES" | grep -qE '(^|/)\.env$|\.local\.yml$'; then
  echo "차단: .env 또는 *.local.yml 파일이 커밋 대상에 포함되어 있습니다." >&2
  echo "해당 파일:" >&2
  echo "$STAGED_FILES" | grep -E '(^|/)\.env$|\.local\.yml$' >&2
  exit 2
fi

# 2. staged 변경 내용에서 비밀 정보 패턴 검사
DIFF=$(git diff --cached 2>/dev/null)

# API 키 패턴: sk-, ghp_, gho_, AKIA로 시작하는 긴 문자열
# password, secret, token, api_key 뒤에 = 또는 :가 오고 실제 값 (환경 변수 참조 ${...} 제외)
SECRETS_FOUND=""

while IFS= read -r line; do
  # 추가된 줄만 검사 (+로 시작)
  if [[ "$line" =~ ^\+ ]]; then
    LINE_CONTENT="${line:1}"

    # API 키 패턴
    if echo "$LINE_CONTENT" | grep -qE '(sk-[a-zA-Z0-9]{20,}|ghp_[a-zA-Z0-9]{36,}|gho_[a-zA-Z0-9]{36,}|AKIA[A-Z0-9]{16,})'; then
      SECRETS_FOUND="${SECRETS_FOUND}API 키 패턴 발견: ${LINE_CONTENT}\n"
    fi

    # password, secret, token, api_key 패턴 (환경 변수 참조 제외)
    if echo "$LINE_CONTENT" | grep -qiE '(password|secret|token|api_key)\s*[=:]\s*[^$]' | grep -qvE '\$\{'; then
      # 환경 변수 참조가 아닌 실제 값인지 추가 확인
      if ! echo "$LINE_CONTENT" | grep -qE '\$\{[^}]+\}'; then
        # 빈 값이나 플레이스홀더가 아닌지 확인
        if echo "$LINE_CONTENT" | grep -qiE '(password|secret|token|api_key)\s*[=:]\s*["\x27]?[a-zA-Z0-9]'; then
          SECRETS_FOUND="${SECRETS_FOUND}민감 정보 패턴 발견: ${LINE_CONTENT}\n"
        fi
      fi
    fi
  fi
done <<< "$DIFF"

if [[ -n "$SECRETS_FOUND" ]]; then
  echo "차단: 커밋 대상에 비밀 정보가 포함되어 있습니다." >&2
  echo -e "$SECRETS_FOUND" >&2
  echo "git diff --cached로 확인하고, 민감 정보를 환경 변수로 대체하세요." >&2
  exit 2
fi

exit 0
