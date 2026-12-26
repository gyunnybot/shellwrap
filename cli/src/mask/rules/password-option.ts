/**
 * 규칙 2: 비밀번호 옵션
 *
 * CLI 옵션으로 전달되는 비밀번호/토큰을 가린다.
 * - mysql -pPassword (mysql류 명령에서만)
 * - --password=value, --password value
 * - --token=value, --token value
 * - curl -u user:pass
 * - Authorization: Bearer/Basic 헤더
 * - sshpass -p value
 */

import type { MaskRule, MaskRuleResult } from '../types.js';
import { MASKED } from '../types.js';

/** mysql류 명령어 (뒤에 공백 또는 줄 시작) */
const MYSQL_COMMANDS = /(?:^|[\s;|&])(?:mysql|mysqldump|mysqladmin|mariadb)\s/;

/**
 * 값이 변수 참조인지 판단
 * 앞뒤 따옴표를 벗긴 뒤 $VAR 또는 ${VAR} 형태인지 확인
 */
function isVariableReference(value: string): boolean {
  let stripped = value;
  // 앞뒤 따옴표 벗기기
  if (
    (stripped.startsWith('"') && stripped.endsWith('"')) ||
    (stripped.startsWith("'") && stripped.endsWith("'"))
  ) {
    stripped = stripped.slice(1, -1);
  }
  // $VAR 또는 ${VAR} 형태인지 확인
  return /^\$\{?[A-Za-z_]/.test(stripped);
}

export const passwordOptionRule: MaskRule = {
  name: 'password-option',
  description: '비밀번호 옵션 (--password, -p, curl -u, Authorization)',

  apply(command: string): MaskRuleResult {
    let masked = command;
    const matches: MaskRuleResult['matches'] = [];

    // 1. mysql류 -p 붙여쓰기: mysql -pPassword
    // mysql, mysqldump, mysqladmin, mariadb 명령에서만
    if (MYSQL_COMMANDS.test(command)) {
      const mysqlPwPattern = /-p(?=[^\s-])([^\s]+)/g;
      let match;
      while ((match = mysqlPwPattern.exec(command)) !== null) {
        const fullMatch = match[0];
        const value = match[1];
        const start = match.index;
        const end = start + fullMatch.length;

        // 값이 변수 참조면 건너뜀
        if (isVariableReference(value)) continue;

        matches.push({
          matched: fullMatch,
          position: { start, end },
        });
      }
    }

    // 2. --password, --passwd, --token, --secret, --api-key, --apikey, --auth
    // 값이 = 또는 공백으로 구분, 따옴표 처리
    const optionPattern = /--(password|passwd|token|secret|api-key|apikey|auth)(?:=|\s+)(["']?)([^\s"']+|[^"]*|[^']*)\2/gi;
    let match;
    while ((match = optionPattern.exec(command)) !== null) {
      const fullMatch = match[0];
      const optionName = match[1];
      const quote = match[2];
      const value = match[3];

      // 값이 변수 참조면 건너뜀
      if (isVariableReference(value)) continue;

      const start = match.index;
      const end = start + fullMatch.length;

      matches.push({
        matched: fullMatch,
        position: { start, end },
      });
    }

    // 3. curl -u user:pass
    const curlUPattern = /\bcurl\b.*?-u\s+([^\s:]+):([^\s]+)/g;
    while ((match = curlUPattern.exec(command)) !== null) {
      const fullMatch = match[0];
      const user = match[1];
      const pass = match[2];

      // 비밀번호가 변수 참조면 건너뜀
      if (isVariableReference(pass)) continue;

      // user:pass 부분만 가림
      const colonIdx = fullMatch.lastIndexOf(':');
      const start = match.index + colonIdx + 1;
      const end = match.index + fullMatch.length;

      matches.push({
        matched: pass,
        position: { start, end },
      });
    }

    // 4. Authorization: Bearer/Basic 헤더
    // -H "Authorization: Bearer xxx" 또는 -H 'Authorization: Basic xxx'
    const authHeaderPattern = /(-H\s*["']?Authorization:\s*(?:Bearer|Basic)\s+)([^\s"']+)/gi;
    while ((match = authHeaderPattern.exec(command)) !== null) {
      const prefix = match[1];
      const token = match[2];

      // 토큰이 변수 참조면 건너뜀
      if (isVariableReference(token)) continue;

      const start = match.index + prefix.length;
      const end = start + token.length;

      matches.push({
        matched: token,
        position: { start, end },
      });
    }

    // 5. sshpass -p value (공백 있음)
    const sshpassPattern = /\bsshpass\s+-p\s+([^\s]+)/g;
    while ((match = sshpassPattern.exec(command)) !== null) {
      const fullMatch = match[0];
      const value = match[1];

      // 값이 변수 참조면 건너뜀
      if (isVariableReference(value)) continue;

      const start = match.index + fullMatch.length - value.length;
      const end = match.index + fullMatch.length;

      matches.push({
        matched: value,
        position: { start, end },
      });
    }

    // 뒤에서부터 치환 (중복 제거 및 정렬)
    const uniqueMatches = deduplicateMatches(matches);
    const sortedMatches = uniqueMatches.sort((a, b) => b.position.start - a.position.start);

    for (const m of sortedMatches) {
      // 옵션 이름은 남기고 값만 가림
      const original = command.slice(m.position.start, m.position.end);

      // -pPassword -> -p[MASKED]
      if (original.startsWith('-p') && !original.startsWith('--')) {
        masked = masked.slice(0, m.position.start) + '-p' + MASKED + masked.slice(m.position.end);
      }
      // --password=value -> --password=[MASKED]
      else if (original.match(/^--\w+=/)) {
        const eqIdx = original.indexOf('=');
        masked =
          masked.slice(0, m.position.start) +
          original.slice(0, eqIdx + 1) +
          MASKED +
          masked.slice(m.position.end);
      }
      // --password value -> --password [MASKED]
      else if (original.match(/^--\w+\s/)) {
        const spaceIdx = original.search(/\s/);
        masked =
          masked.slice(0, m.position.start) +
          original.slice(0, spaceIdx + 1) +
          MASKED +
          masked.slice(m.position.end);
      }
      // 그 외 (Authorization 토큰, curl -u 비밀번호 등)
      else {
        masked = masked.slice(0, m.position.start) + MASKED + masked.slice(m.position.end);
      }
    }

    return { masked, matches: uniqueMatches };
  },
};

/** 중복 매칭 제거 (겹치는 범위) */
function deduplicateMatches(
  matches: MaskRuleResult['matches']
): MaskRuleResult['matches'] {
  if (matches.length === 0) return [];

  const sorted = [...matches].sort((a, b) => a.position.start - b.position.start);
  const result: MaskRuleResult['matches'] = [sorted[0]];

  for (let i = 1; i < sorted.length; i++) {
    const last = result[result.length - 1];
    const curr = sorted[i];

    // 겹치지 않으면 추가
    if (curr.position.start >= last.position.end) {
      result.push(curr);
    }
    // 겹치면 더 긴 것 선택
    else if (curr.position.end > last.position.end) {
      result[result.length - 1] = curr;
    }
  }

  return result;
}
