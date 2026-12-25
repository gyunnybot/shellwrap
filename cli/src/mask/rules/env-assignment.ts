/**
 * 규칙 3: 환경 변수 대입
 *
 * 민감한 이름을 가진 환경 변수에 값을 대입하는 경우를 가린다.
 * - export OPENAI_API_KEY=sk-xxx
 * - DB_PASSWORD=secret npm start
 * - curl -d "password=secret&user=admin"
 *
 * 가리지 않는 경우:
 * - ${VAR}, $VAR 형태의 값 (변수 참조)
 * - 키워드가 단어의 일부인 경우 (KEYBOARD, MONKEY)
 */

import type { MaskRule, MaskRuleResult } from '../types.js';
import { MASKED } from '../types.js';

/** 민감한 키워드 (대소문자 무시) */
const SENSITIVE_KEYWORDS = ['KEY', 'TOKEN', 'SECRET', 'PASSWORD', 'PASSWD', 'CREDENTIAL', 'CREDENTIALS', 'AUTH'];

/** 키워드가 _로 구분된 단어인지 확인하는 패턴 */
function containsSensitiveKeyword(varName: string): boolean {
  const upperName = varName.toUpperCase();
  const parts = upperName.split('_');

  return parts.some((part) => SENSITIVE_KEYWORDS.includes(part));
}

export const envAssignmentRule: MaskRule = {
  name: 'env-assignment',
  description: '환경 변수 대입 (KEY, TOKEN, SECRET, PASSWORD 등)',

  apply(command: string): MaskRuleResult {
    let masked = command;
    const matches: MaskRuleResult['matches'] = [];

    // 1. 대문자 환경 변수: VAR_NAME=value
    // 키워드가 _로 구분된 단어일 때만
    const envPattern = /\b([A-Z][A-Z0-9_]*[A-Z0-9])=([^\s&"']+|"[^"]*"|'[^']*')/g;
    let match;
    while ((match = envPattern.exec(command)) !== null) {
      const varName = match[1];
      const rawValue = match[2];

      if (!containsSensitiveKeyword(varName)) continue;

      // 값에서 따옴표 제거
      let value = rawValue;
      if ((rawValue.startsWith('"') && rawValue.endsWith('"')) ||
          (rawValue.startsWith("'") && rawValue.endsWith("'"))) {
        value = rawValue.slice(1, -1);
      }

      // 변수 참조면 건너뜀
      if (/^\$\{?[A-Za-z_]/.test(value)) continue;

      const valueStart = match.index + varName.length + 1; // VAR= 다음
      const valueEnd = match.index + match[0].length;

      matches.push({
        matched: rawValue,
        position: { start: valueStart, end: valueEnd },
      });
    }

    // 2. 소문자 키=값 (curl -d 등): password=secret, token=xxx, api_key=xxx
    const lowerKeyPattern = /\b(password|passwd|token|secret|api_key|apikey|auth)=([^\s&"']+)/gi;
    while ((match = lowerKeyPattern.exec(command)) !== null) {
      const key = match[1];
      const value = match[2];

      // 변수 참조면 건너뜀
      if (/^\$\{?[A-Za-z_]/.test(value)) continue;

      const valueStart = match.index + key.length + 1;
      const valueEnd = match.index + match[0].length;

      matches.push({
        matched: value,
        position: { start: valueStart, end: valueEnd },
      });
    }

    // 3. YAML 형식: password: value (변수 참조가 아닌 경우만)
    const yamlPattern = /\b(password|passwd|token|secret|api_key|apikey|auth):\s*([^\s"'$][^\s]*|"[^"$][^"]*"|'[^'$][^']*')/gi;
    while ((match = yamlPattern.exec(command)) !== null) {
      const key = match[1];
      const rawValue = match[2];

      // 값이 $ 로 시작하면 변수 참조
      let value = rawValue;
      if ((rawValue.startsWith('"') && rawValue.endsWith('"')) ||
          (rawValue.startsWith("'") && rawValue.endsWith("'"))) {
        value = rawValue.slice(1, -1);
      }
      if (/^\$/.test(value)) continue;

      const colonIdx = command.indexOf(':', match.index);
      const valueStart = colonIdx + 1 + (command.slice(colonIdx + 1).length - command.slice(colonIdx + 1).trimStart().length);
      const valueEnd = match.index + match[0].length;

      matches.push({
        matched: rawValue,
        position: { start: valueStart, end: valueEnd },
      });
    }

    // 뒤에서부터 치환 (중복 제거 및 정렬)
    const uniqueMatches = deduplicateMatches(matches);
    const sortedMatches = uniqueMatches.sort((a, b) => b.position.start - a.position.start);

    for (const m of sortedMatches) {
      masked = masked.slice(0, m.position.start) + MASKED + masked.slice(m.position.end);
    }

    return { masked, matches: uniqueMatches };
  },
};

/** 중복 매칭 제거 */
function deduplicateMatches(
  matches: MaskRuleResult['matches']
): MaskRuleResult['matches'] {
  if (matches.length === 0) return [];

  const sorted = [...matches].sort((a, b) => a.position.start - b.position.start);
  const result: MaskRuleResult['matches'] = [sorted[0]];

  for (let i = 1; i < sorted.length; i++) {
    const last = result[result.length - 1];
    const curr = sorted[i];

    if (curr.position.start >= last.position.end) {
      result.push(curr);
    } else if (curr.position.end > last.position.end) {
      result[result.length - 1] = curr;
    }
  }

  return result;
}
