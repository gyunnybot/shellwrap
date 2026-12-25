/**
 * 셸 명령어 토큰화
 *
 * shell-quote 라이브러리를 사용하여 셸 문법에 맞게 토큰화한다.
 * - 따옴표 안의 |, ; 등은 나누지 않음
 * - 환경 변수는 $이름 형태로 유지
 * - glob 패턴, 리다이렉션, 주석 처리
 */

import { parse } from 'shell-quote';
import type { Token } from './types.js';

/**
 * 명령어 문자열을 토큰 배열로 변환
 *
 * @param command 명령어 문자열
 * @returns 토큰 배열
 */
export function tokenize(command: string): Token[] {
  // 줄바꿈을 ;로 변환 (여러 줄 명령어 처리)
  const normalized = command.replace(/\n/g, ' ; ');

  // shell-quote parse 옵션
  // env 함수를 제공하여 $VAR, ${VAR}가 빈 문자열이 되지 않고 유지되게 함
  const tokens = parse(normalized, (varName: string) => `$${varName}`);

  return tokens as Token[];
}

/**
 * 토큰이 연산자인지 확인
 */
export function isOperator(token: Token): token is { op: string } {
  return typeof token === 'object' && token !== null && 'op' in token;
}

/**
 * 토큰이 주석인지 확인
 */
export function isComment(token: Token): token is { comment: string } {
  return typeof token === 'object' && token !== null && 'comment' in token;
}

/**
 * 토큰이 glob 패턴인지 확인
 */
export function isGlob(token: Token): token is { pattern: string; op: 'glob' } {
  return typeof token === 'object' && token !== null && 'pattern' in token;
}

/**
 * 토큰이 문자열인지 확인
 */
export function isString(token: Token): token is string {
  return typeof token === 'string';
}

/**
 * 연산자가 명령어를 분리하는 연산자인지 확인
 */
export function isPipelineOperator(op: string): boolean {
  return ['|', '&&', '||', ';', '|&'].includes(op);
}

/**
 * 연산자가 백그라운드 실행인지 확인
 */
export function isBackgroundOperator(op: string): boolean {
  return op === '&';
}

/**
 * 연산자가 리다이렉션인지 확인
 */
export function isRedirection(op: string): boolean {
  return ['>', '>>', '<', '<<', '2>', '2>>', '&>', '&>>', '2>&1', '1>&2'].includes(op);
}
