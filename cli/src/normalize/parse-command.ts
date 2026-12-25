/**
 * 단일 명령어 파싱 및 정규화
 */

import type { NormalizedCommand, Token } from './types.js';
import { isString, isGlob } from './tokenize.js';
import { SUBCOMMAND_TOOLS } from './subcommands.js';

/** 건너뛸 접두사 명령어 */
const SKIP_PREFIXES = ['sudo', 'time', 'nohup', 'env', 'command', 'exec'];

/** sudo 옵션 (값을 받는 것) */
const SUDO_OPTIONS_WITH_VALUE = ['-u', '-g', '-C', '-D', '-p', '-r', '-t', '-T', '-h'];

/** 알려진 경로 형태 명령어 (그대로 유지) */
const KNOWN_PATH_COMMANDS = ['./gradlew', './mvnw'];

interface SubcommandDict {
  [key: string]: SubcommandDict;
}

/**
 * 토큰이 경로인지 판단
 */
function isPath(token: string): boolean {
  // URL 스킴은 경로가 아님 (s3://, http:// 등)
  if (/^[a-zA-Z][a-zA-Z0-9+.-]*:\/\//.test(token)) return false;
  // 현재/상위 디렉토리
  if (token === '.') return true;
  if (token === '..') return true;
  // 절대/상대 경로
  if (token.startsWith('/')) return true;
  if (token.startsWith('~/')) return true;
  if (token.startsWith('./')) return true;
  if (token.startsWith('../')) return true;
  if (token.includes('/')) return true;
  // 이름.확장자 (다중 확장자 허용: file.tar.gz, app.min.js 등)
  if (/^[^.]+(\.[a-zA-Z0-9]+)+$/.test(token)) return true;
  return false;
}

/**
 * 토큰이 환경 변수 지정인지 판단 (VAR=value)
 */
function isEnvAssignment(token: string): boolean {
  return /^[A-Za-z_][A-Za-z0-9_]*=/.test(token);
}

/**
 * 토큰이 옵션인지 판단
 */
function isOption(token: string): boolean {
  return token.startsWith('-');
}

/**
 * 옵션 정규화
 */
function normalizeOption(token: string): string {
  // 긴 옵션: --name=value
  if (token.startsWith('--') && token.includes('=')) {
    const eqIndex = token.indexOf('=');
    return token.slice(0, eqIndex + 1) + '<ARG>';
  }

  // 짧은 옵션: -x...
  if (token.startsWith('-') && !token.startsWith('--')) {
    if (token === '-') return token;

    const rest = token.slice(2);

    // 영문자만 있으면 옵션 묶음 (-xzvf)
    if (/^[a-zA-Z]*$/.test(rest)) {
      return token;
    }

    // 숫자, :, =, /, ., [ 등이 있으면 값으로 판단
    if (rest && /[0-9:=/.[\]]/.test(rest)) {
      return token.slice(0, 2) + '<ARG>';
    }

    // [MASKED] 처리
    if (rest.includes('[MASKED]') || rest.includes('[')) {
      return token.slice(0, 2) + '<ARG>';
    }
  }

  return token;
}

/**
 * 인자 정규화
 */
function normalizeArg(token: string): string {
  if (token.startsWith('$')) {
    return '<ARG>';
  }
  if (isPath(token)) {
    return '<PATH>';
  }
  return '<ARG>';
}

/**
 * 명령어 이름 정규화
 */
function normalizeCommandName(token: string): string {
  if (KNOWN_PATH_COMMANDS.includes(token)) {
    return token;
  }
  // 옵션이 명령어 위치에 있으면 옵션으로 정규화
  if (token.startsWith('-')) {
    return normalizeOption(token);
  }
  if (token.startsWith('/') || token.startsWith('./') || token.startsWith('../')) {
    return '<PATH>';
  }
  return token;
}

/**
 * 토큰 배열에서 단일 명령어 파싱
 */
export function parseCommand(tokens: Token[]): NormalizedCommand | null {
  if (tokens.length === 0) return null;

  // 토큰을 문자열로 변환
  const stringTokens: string[] = [];
  for (const token of tokens) {
    if (isString(token)) {
      stringTokens.push(token);
    } else if (isGlob(token)) {
      stringTokens.push(token.pattern);
    }
  }

  if (stringTokens.length === 0) return null;

  let index = 0;

  // 1. 환경 변수 지정 건너뛰기
  while (index < stringTokens.length && isEnvAssignment(stringTokens[index])) {
    index++;
  }

  // 2. 접두사 명령어 건너뛰기
  while (index < stringTokens.length) {
    const token = stringTokens[index];

    if (SKIP_PREFIXES.includes(token)) {
      index++;

      if (token === 'sudo') {
        // sudo 옵션 건너뛰기
        while (index < stringTokens.length) {
          const opt = stringTokens[index];
          if (opt.startsWith('-')) {
            index++;
            if (SUDO_OPTIONS_WITH_VALUE.includes(opt) && index < stringTokens.length && !stringTokens[index].startsWith('-')) {
              index++;
            }
          } else {
            break;
          }
        }
      } else if (token === 'env') {
        // env 뒤의 환경 변수 지정 건너뛰기
        while (index < stringTokens.length && isEnvAssignment(stringTokens[index])) {
          index++;
        }
      }
    } else {
      break;
    }
  }

  if (index >= stringTokens.length) return null;

  // 3. 명령어 이름 추출
  const rawName = stringTokens[index];
  const name = normalizeCommandName(rawName);
  index++;

  if (name === '<PATH>') {
    return {
      name: '<PATH>',
      subcommands: [],
      options: [],
      normalized: '<PATH>',
    };
  }

  // 4. 서브커맨드 매칭 (옵션 건너뛰고 순서대로)
  const toolName = KNOWN_PATH_COMMANDS.includes(rawName) ? rawName : name;
  const toolDict = SUBCOMMAND_TOOLS[toolName] as SubcommandDict | undefined;

  const subcommands: string[] = [];
  const options: string[] = [];
  const normalizedParts: string[] = [name];

  let currentDict: SubcommandDict | undefined = toolDict;

  for (let i = index; i < stringTokens.length; i++) {
    const token = stringTokens[i];

    if (isOption(token)) {
      // 옵션은 정규화해서 추가
      const normalized = normalizeOption(token);
      options.push(normalized);
      normalizedParts.push(normalized);
    } else {
      // 서브커맨드 사전에 있으면 서브커맨드로 유지
      if (currentDict && token in currentDict) {
        subcommands.push(token);
        normalizedParts.push(token);
        const nextDict = currentDict[token];
        // 하위 사전이 비어있으면 현재 사전 유지 (동일 레벨 서브커맨드 허용: clean package)
        if (Object.keys(nextDict).length > 0) {
          currentDict = nextDict;
        }
      } else {
        // 사전에 없으면 인자로 처리
        const normalized = normalizeArg(token);
        normalizedParts.push(normalized);
        // currentDict는 유지! 옵션의 인자일 수 있으므로 이후에도 서브커맨드 매칭 시도
      }
    }
  }

  return {
    name,
    subcommands,
    options,
    normalized: normalizedParts.join(' '),
  };
}
