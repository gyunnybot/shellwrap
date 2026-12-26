/**
 * 단축키 이름 생성
 *
 * 명령어에서 단축키 이름을 추출하고, 충돌을 회피한다.
 */

import { SHELL_BUILTINS } from '../system/shell-builtins.js';

/** 최소 단축키 이름 길이 */
const MIN_ALIAS_LENGTH = 2;
/** 최대 단축키 이름 길이 */
const MAX_ALIAS_LENGTH = 10;

/**
 * 정규화된 명령어에서 단축키 이름을 생성한다.
 *
 * 규칙:
 * 1. 각 명령어(&&, ;, | 로 구분)의 이름과 서브커맨드 첫 글자를 추출
 * 2. 모두 이어붙여 최소 2글자 이상
 * 3. 충돌 시 글자 추가
 *
 * @param normalizedCommand - 정규화된 명령어 (서브커맨드가 보존됨)
 * @param installedExecutables - 설치된 실행 파일 집합
 * @param historyCommandNames - 히스토리에 나온 명령어 이름들
 */
export function generateAliasName(
  normalizedCommand: string,
  installedExecutables: Set<string>,
  historyCommandNames: Set<string>,
): string {
  // 연결 명령어 분리: &&, ;, | 로 구분
  const parts = normalizedCommand.split(/\s*(?:&&|\|\||[;|])\s*/);

  // 각 부분에서 이름 조각 추출
  const nameFragments: { base: string; full: string }[] = [];

  for (const part of parts) {
    const fragment = extractNameFragment(part.trim());
    if (fragment) {
      nameFragments.push(fragment);
    }
  }

  if (nameFragments.length === 0) {
    // fallback: 첫 단어 사용
    const firstWord = normalizedCommand.split(/\s+/)[0] || 'cmd';
    nameFragments.push({ base: firstWord[0], full: firstWord });
  }

  // 기본 이름 생성 (각 조각의 첫 글자)
  let baseName = nameFragments.map((f) => f.base).join('');

  // 최소 길이 보장
  if (baseName.length < MIN_ALIAS_LENGTH && nameFragments.length > 0) {
    // 첫 번째 조각에서 더 가져옴
    const needed = MIN_ALIAS_LENGTH - baseName.length;
    const extra = nameFragments[0].full.slice(1, 1 + needed);
    baseName = nameFragments[0].base + extra + nameFragments.slice(1).map((f) => f.base).join('');
  }

  // 충돌 확인 및 회피
  const reserved = new Set([...SHELL_BUILTINS, ...installedExecutables, ...historyCommandNames]);

  if (!reserved.has(baseName) && baseName.length >= MIN_ALIAS_LENGTH) {
    return baseName;
  }

  // 충돌 회피: 각 조각에서 글자 추가
  return resolveCollision(baseName, nameFragments, reserved);
}

/**
 * 명령어 한 부분에서 이름 조각을 추출한다.
 * 명령어 이름 + 서브커맨드들의 첫 글자
 */
function extractNameFragment(part: string): { base: string; full: string } | null {
  if (!part) return null;

  const tokens = part.split(/\s+/);
  if (tokens.length === 0) return null;

  // 건너뛰는 앞단어
  const skipWords = new Set(['sudo', 'time', 'nohup', 'env', 'command', 'exec']);
  let startIdx = 0;

  while (startIdx < tokens.length) {
    const token = tokens[startIdx];
    // 환경 변수 지정 (VAR=value)
    if (token.includes('=') && !token.startsWith('-')) {
      startIdx++;
      continue;
    }
    // 건너뛰는 단어
    if (skipWords.has(token)) {
      startIdx++;
      continue;
    }
    // sudo -u user 같은 옵션 처리
    if (token.startsWith('-')) {
      startIdx++;
      // 옵션 값이 있으면 그것도 건너뜀
      if (startIdx < tokens.length && !tokens[startIdx].startsWith('-')) {
        startIdx++;
      }
      continue;
    }
    break;
  }

  if (startIdx >= tokens.length) return null;

  const cmdName = tokens[startIdx];
  // <PATH> 같은 플레이스홀더는 건너뜀
  if (cmdName.startsWith('<') && cmdName.endsWith('>')) return null;

  // 명령어 이름 첫 글자
  let base = cmdName[0].toLowerCase();
  const full = cmdName.toLowerCase();

  // 서브커맨드 추출 (옵션이 아닌 단어들)
  for (let i = startIdx + 1; i < tokens.length; i++) {
    const token = tokens[i];
    // 옵션은 건너뜀
    if (token.startsWith('-')) continue;
    // 플레이스홀더는 건너뜀
    if (token.startsWith('<') && token.endsWith('>')) continue;
    // 서브커맨드로 간주하고 첫 글자 추가
    base += token[0].toLowerCase();
  }

  return { base, full };
}

/**
 * 이름 충돌을 회피한다.
 */
function resolveCollision(
  baseName: string,
  fragments: { base: string; full: string }[],
  reserved: Set<string>,
): string {
  // 전략 1: 각 조각에서 글자 추가
  const fullNames = fragments.map((f) => f.full);

  for (let extraLen = 1; extraLen <= 3; extraLen++) {
    // 마지막 조각부터 글자 추가 시도
    for (let fragIdx = fragments.length - 1; fragIdx >= 0; fragIdx--) {
      const fragment = fullNames[fragIdx];
      const currentBase = fragments[fragIdx].base;

      // 현재 조각에서 추가 글자
      const extra = fragment.slice(currentBase.length, currentBase.length + extraLen);
      if (!extra) continue;

      // 새 이름 조합
      const before = fragments.slice(0, fragIdx).map((f) => f.base).join('');
      const after = fragments.slice(fragIdx + 1).map((f) => f.base).join('');
      const newName = before + currentBase + extra + after;

      if (newName.length >= MIN_ALIAS_LENGTH && newName.length <= MAX_ALIAS_LENGTH && !reserved.has(newName)) {
        return newName;
      }
    }
  }

  // 전략 2: 숫자 붙이기
  for (let num = 2; num <= 99; num++) {
    const newName = baseName + num;
    if (newName.length <= MAX_ALIAS_LENGTH && !reserved.has(newName)) {
      return newName;
    }
  }

  // 최후의 수단
  return baseName + '_alias';
}
