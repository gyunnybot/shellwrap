/**
 * 규칙 4: URL 속 계정 정보
 *
 * URL에 포함된 user:password@ 형태의 인증 정보를 가린다.
 * - https://user:pass@example.com
 * - mysql://root:password@localhost
 *
 * 가리지 않는 경우:
 * - https://host:8080/path (포트는 비밀번호가 아님)
 */

import type { MaskRule, MaskRuleResult } from '../types.js';
import { MASKED } from '../types.js';

export const urlCredentialRule: MaskRule = {
  name: 'url-credential',
  description: 'URL 속 계정 정보 (user:pass@host)',

  apply(command: string): MaskRuleResult {
    let masked = command;
    const matches: MaskRuleResult['matches'] = [];

    // protocol://user:password@host
    // user와 password에 /, 공백, @ 불가
    // password 뒤에 @가 와야 함 (포트와 구분)
    const urlCredPattern = /:\/\/([^\s/:@]+):([^\s/:@]+)@/g;

    let match;
    while ((match = urlCredPattern.exec(command)) !== null) {
      const fullMatch = match[0]; // ://user:pass@
      const user = match[1];
      const pass = match[2];

      // 비밀번호가 순수 숫자면 포트일 수 있으므로 건너뜀
      // (하지만 @가 뒤에 오므로 대부분 비밀번호가 맞음)
      // 길이가 너무 짧으면(1-2자) 의심
      if (pass.length <= 2 && /^\d+$/.test(pass)) continue;

      // ://user: 까지의 길이를 계산해서 비밀번호 위치 찾기
      const prefixLen = `://${user}:`.length;
      const start = match.index + prefixLen;
      const end = start + pass.length;

      matches.push({
        matched: pass,
        position: { start, end },
      });
    }

    // 뒤에서부터 치환
    const sortedMatches = [...matches].sort((a, b) => b.position.start - a.position.start);

    for (const m of sortedMatches) {
      masked = masked.slice(0, m.position.start) + MASKED + masked.slice(m.position.end);
    }

    return { masked, matches };
  },
};
