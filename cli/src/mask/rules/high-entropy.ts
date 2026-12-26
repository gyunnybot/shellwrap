/**
 * 규칙 5: 고엔트로피 무작위 문자열
 *
 * API 키나 토큰처럼 보이는 무작위 문자열을 엔트로피 기반으로 탐지한다.
 *
 * 조건:
 * 1. 길이 16자 이상
 * 2. 영문자와 숫자가 둘 다 포함됨
 * 3. `-`나 `_`로 영단어를 이은 형태가 아님
 * 4. `/`나 `.`이 들어 있지 않음
 * 5. 안전 패턴에 해당하지 않음
 * 6. 엔트로피 3.5 bits/char 이상
 */

import type { MaskRule, MaskRuleResult } from '../types.js';
import { MASKED } from '../types.js';
import { isHighEntropyString } from '../entropy.js';

export const highEntropyRule: MaskRule = {
  name: 'high-entropy',
  description: '고엔트로피 무작위 문자열 (16자+, 영숫자 혼합)',

  apply(command: string): MaskRuleResult {
    let masked = command;
    const matches: MaskRuleResult['matches'] = [];

    // 16자 이상의 영숫자+일부 특수문자 조합 추출
    // /, . 은 제외 (경로, 도메인)
    const candidatePattern = /\b[A-Za-z0-9_-]{16,}\b/g;

    let match;
    while ((match = candidatePattern.exec(command)) !== null) {
      const candidate = match[0];
      const start = match.index;
      const end = start + candidate.length;

      // 경로나 도메인의 일부면 건너뜀 (앞뒤에 / 또는 . 있음)
      const before = start > 0 ? command[start - 1] : '';
      const after = end < command.length ? command[end] : '';
      if (before === '/' || after === '/' || before === '.' || after === '.') {
        continue;
      }

      // 고엔트로피 문자열인지 확인
      if (isHighEntropyString(candidate)) {
        matches.push({
          matched: candidate,
          position: { start, end },
        });
      }
    }

    // 뒤에서부터 치환
    const sortedMatches = [...matches].sort((a, b) => b.position.start - a.position.start);

    for (const m of sortedMatches) {
      masked = masked.slice(0, m.position.start) + MASKED + masked.slice(m.position.end);
    }

    return { masked, matches };
  },
};
