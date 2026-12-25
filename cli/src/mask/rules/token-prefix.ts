/**
 * 규칙 1: 알려진 토큰 접두사
 *
 * 주요 서비스의 API 키/토큰 형식을 정규식으로 매칭한다.
 */

import type { MaskRule, MaskRuleResult } from '../types.js';
import { MASKED } from '../types.js';

/**
 * 토큰 패턴 목록
 *
 * 각 서비스의 공식 토큰 형식을 따른다.
 * - OpenAI: sk-[proj-|ant-api03-|...]로 시작, 48~200자
 * - GitHub PAT: ghp_, gho_, ghs_, ghr_, ghu_ + 36자 영숫자
 * - GitHub PAT (new): github_pat_ + 22자_영숫자
 * - AWS Access Key: AKIA/ASIA + 16자 대문자+숫자
 * - Slack: xoxb-, xoxp-, xoxa-, xoxr-, xoxs- + 가변
 * - npm: npm_ + 36자
 * - PyPI: pypi- + 가변
 * - GitLab PAT: glpat- + 20자
 * - Google API: AIza + 35자
 * - Stripe: sk_live_, sk_test_, rk_live_ + 24자
 * - JWT: eyJ로 시작, .으로 나뉜 3부분
 */
const TOKEN_PATTERNS: Array<{ pattern: RegExp; name: string }> = [
  // OpenAI (sk-ant-api03-..., sk-proj-..., sk-... 등)
  { pattern: /\bsk-[A-Za-z0-9_-]{20,}\b/g, name: 'OpenAI API Key' },

  // GitHub PAT (ghp_, gho_, ghs_, ghr_, ghu_)
  { pattern: /\bgh[porsu]_[A-Za-z0-9]{36,}\b/g, name: 'GitHub PAT' },

  // GitHub PAT (new format: github_pat_)
  { pattern: /\bgithub_pat_[A-Za-z0-9_]{22,}\b/g, name: 'GitHub PAT (new)' },

  // AWS Access Key (AKIA for permanent, ASIA for temporary)
  { pattern: /\b(AKIA|ASIA)[A-Z0-9]{16}\b/g, name: 'AWS Access Key' },

  // Slack tokens
  { pattern: /\bxox[bpars]-[A-Za-z0-9-]{10,}\b/g, name: 'Slack Token' },

  // npm tokens
  { pattern: /\bnpm_[A-Za-z0-9]{36,}\b/g, name: 'npm Token' },

  // PyPI tokens
  { pattern: /\bpypi-[A-Za-z0-9_-]{16,}\b/g, name: 'PyPI Token' },

  // GitLab PAT
  { pattern: /\bglpat-[A-Za-z0-9_-]{20,}\b/g, name: 'GitLab PAT' },

  // Google API Key (AIza + 35자)
  { pattern: /\bAIza[A-Za-z0-9_-]{35}\b/g, name: 'Google API Key' },

  // Stripe keys (sk_live_, sk_test_, rk_live_)
  { pattern: /\b[sr]k_(live|test)_[A-Za-z0-9]{24,}\b/g, name: 'Stripe Key' },

  // JWT (eyJ로 시작, .으로 나뉜 3부분)
  // Header와 Payload는 base64, Signature는 base64url
  { pattern: /\beyJ[A-Za-z0-9_-]*\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\b/g, name: 'JWT' },
];

export const tokenPrefixRule: MaskRule = {
  name: 'token-prefix',
  description: '알려진 토큰 접두사 (sk-, ghp_, AKIA, xox, npm_, etc.)',

  apply(command: string): MaskRuleResult {
    let masked = command;
    const matches: MaskRuleResult['matches'] = [];

    for (const { pattern } of TOKEN_PATTERNS) {
      // 패턴마다 새로운 정규식 인스턴스 생성 (lastIndex 초기화)
      const regex = new RegExp(pattern.source, pattern.flags);
      let match;

      while ((match = regex.exec(command)) !== null) {
        const start = match.index;
        const end = start + match[0].length;

        // 이미 가려진 부분인지 확인
        const beforeMasked = masked.slice(0, start);
        const maskedCount = (beforeMasked.match(/\[MASKED\]/g) || []).length;
        const offset = maskedCount * (MASKED.length - '[MASKED]'.length);

        matches.push({
          matched: match[0],
          position: { start, end },
        });
      }
    }

    // 뒤에서부터 치환 (인덱스 유지)
    const sortedMatches = [...matches].sort((a, b) => b.position.start - a.position.start);
    for (const m of sortedMatches) {
      masked = masked.slice(0, m.position.start) + MASKED + masked.slice(m.position.end);
    }

    return { masked, matches };
  },
};
