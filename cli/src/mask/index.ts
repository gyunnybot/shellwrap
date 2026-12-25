/**
 * 민감 정보 가리기 공개 API
 */

import type { MaskResult, MaskMatch, MaskSummary } from './types.js';
import { MASKED } from './types.js';
import { rules } from './rules/index.js';

export type { MaskResult, MaskMatch, MaskSummary } from './types.js';
export { MASKED } from './types.js';
export { calculateEntropy, isHighEntropyString } from './entropy.js';

/**
 * 명령어에서 민감 정보를 가림
 */
export function maskCommand(command: string): MaskResult {
  let masked = command;
  const allMatches: MaskMatch[] = [];

  // 각 규칙을 순서대로 적용
  for (const rule of rules) {
    const result = rule.apply(masked);

    // 매칭 정보에 규칙 이름 추가
    for (const match of result.matches) {
      allMatches.push({
        ...match,
        rule: rule.name,
      });
    }

    masked = result.masked;
  }

  return {
    original: command,
    masked,
    matches: allMatches,
  };
}

/**
 * 여러 명령어를 가리고 요약 반환
 */
export function maskCommands(commands: string[]): {
  results: MaskResult[];
  summary: MaskSummary;
} {
  const results: MaskResult[] = [];
  const byRule: Record<string, number> = {};
  let maskedCommands = 0;
  let totalMatches = 0;

  for (const command of commands) {
    const result = maskCommand(command);
    results.push(result);

    if (result.matches.length > 0) {
      maskedCommands++;
      totalMatches += result.matches.length;

      for (const match of result.matches) {
        byRule[match.rule] = (byRule[match.rule] || 0) + 1;
      }
    }
  }

  return {
    results,
    summary: {
      totalCommands: commands.length,
      maskedCommands,
      totalMatches,
      byRule,
    },
  };
}
