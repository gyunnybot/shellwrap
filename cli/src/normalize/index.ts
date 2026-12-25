/**
 * 명령어 정규화 공개 API
 *
 * 가려진 명령어를 서버로 보낼 형태로 정리한다.
 * - 파이프, &&, ||, ; 로 분리
 * - 명령어 이름과 서브커맨드 유지
 * - 옵션 유지 (값은 가림)
 * - 인자는 <PATH> 또는 <ARG>로 변환
 */

import type { NormalizedCommand, NormalizeResult, Token } from './types.js';
import { tokenize, isOperator, isComment, isString, isGlob, isPipelineOperator, isRedirection, isBackgroundOperator } from './tokenize.js';
import { parseCommand } from './parse-command.js';

export { NORMALIZER_VERSION } from './types.js';
export type { NormalizedCommand, NormalizeResult } from './types.js';

/**
 * 명령어 정규화
 *
 * @param command 가려진 명령어 문자열
 * @returns 정규화 결과
 */
export function normalizeCommand(command: string): NormalizeResult {
  const tokens = tokenize(command);
  const commands: NormalizedCommand[] = [];
  const normalizedParts: string[] = [];

  // 현재 명령어를 구성하는 토큰들
  let currentTokens: Token[] = [];
  // 리다이렉션 대상 대기 중
  let expectingRedirectionTarget = false;
  let lastRedirectionOp = '';

  for (const token of tokens) {
    // 주석은 무시
    if (isComment(token)) {
      continue;
    }

    // glob은 명령어 토큰으로 처리 (isOperator보다 먼저 체크)
    if (isGlob(token)) {
      if (expectingRedirectionTarget) {
        normalizedParts.push('<PATH>');
        expectingRedirectionTarget = false;
      } else {
        currentTokens.push(token);
      }
      continue;
    }

    if (isOperator(token)) {
      const op = token.op;

      // 리다이렉션 연산자
      if (isRedirection(op)) {
        // 현재 명령어 완료
        if (currentTokens.length > 0) {
          const parsed = parseCommand(currentTokens);
          if (parsed) {
            commands.push(parsed);
            normalizedParts.push(parsed.normalized);
          }
          currentTokens = [];
        }
        normalizedParts.push(op);
        expectingRedirectionTarget = true;
        lastRedirectionOp = op;
        continue;
      }

      // 파이프라인 연산자
      if (isPipelineOperator(op)) {
        // 현재 명령어 완료
        if (currentTokens.length > 0) {
          const parsed = parseCommand(currentTokens);
          if (parsed) {
            commands.push(parsed);
            normalizedParts.push(parsed.normalized);
          }
          currentTokens = [];
        }
        normalizedParts.push(op);
        expectingRedirectionTarget = false;
        continue;
      }

      // 백그라운드 연산자는 무시
      if (isBackgroundOperator(op)) {
        continue;
      }

      // 그 외 연산자는 무시 (glob 등)
      continue;
    }

    // 리다이렉션 대상
    if (expectingRedirectionTarget) {
      normalizedParts.push('<PATH>');
      expectingRedirectionTarget = false;
      continue;
    }

    // 문자열 또는 glob 토큰
    if (isString(token) || isGlob(token)) {
      currentTokens.push(token);
    }
  }

  // 마지막 명령어 처리
  if (currentTokens.length > 0) {
    const parsed = parseCommand(currentTokens);
    if (parsed) {
      commands.push(parsed);
      normalizedParts.push(parsed.normalized);
    }
  }

  // 정규화된 문자열 조립
  let normalized = '';
  for (let i = 0; i < normalizedParts.length; i++) {
    const part = normalizedParts[i];
    const prev = i > 0 ? normalizedParts[i - 1] : '';

    // 연산자 주변 공백 처리
    if (['|', '&&', '||', ';', '>', '>>', '<', '2>', '2>>', '&>', '&>>'].includes(part)) {
      normalized += ' ' + part + ' ';
    } else if (['|', '&&', '||', ';', '>', '>>', '<', '2>', '2>>', '&>', '&>>'].includes(prev)) {
      normalized += part;
    } else if (i > 0) {
      normalized += ' ' + part;
    } else {
      normalized += part;
    }
  }

  // 여러 공백을 하나로, 앞뒤 공백 제거
  normalized = normalized.replace(/\s+/g, ' ').trim();

  return {
    original: command,
    commands,
    normalized,
  };
}

/**
 * 여러 명령어 정규화
 */
export function normalizeCommands(commands: string[]): NormalizeResult[] {
  return commands.map(normalizeCommand);
}
