/**
 * 단축키 후보 계산
 *
 * 자주 입력하는 긴 명령어에 대해 단축키(alias)를 추천한다.
 * 카드 6(단축키 선물)에 사용.
 */

import { generateAliasName } from './alias-name.js';

/** 서버로 보내는 값 */
export interface AliasPayload {
  /** 정규화된 명령어 */
  command: string;
  /** 등장 횟수 */
  count: number;
  /** 원래 명령어 글자 수 */
  length: number;
  /** 추천 단축키 이름 */
  suggestedAlias: string;
}

/** 터미널 출력용 (서버로 보내지 않음) */
export interface AliasLocal {
  /** 가린 명령어 (정규화 전) */
  originalCommand: string;
  /** alias 설정 줄 */
  aliasLine: string;
}

/** 단축키 추천 결과 */
export interface AliasSuggestionResult {
  /** 서버 업로드용 */
  payload: AliasPayload;
  /** 터미널 출력용 (서버로 보내지 않음) */
  local: AliasLocal;
}

/** 최소 명령어 길이 */
const MIN_LENGTH = 20;
/** 최소 등장 횟수 */
const MIN_COUNT = 10;
/** 마스킹 토큰 */
const MASKED_TOKEN = '[MASKED]';

/**
 * 단축키 후보를 계산한다.
 *
 * @param maskedCommands - 가리기만 한 명령어 (정규화 전)
 * @param normalizedCommands - 정규화된 명령어 (병렬 배열)
 * @param installedExecutables - 설치된 실행 파일 집합 (3단계)
 * @param historyCommandNames - 히스토리에 나온 명령어 이름들 (별칭 충돌 방지)
 * @returns 가장 점수가 높은 후보, 없으면 null
 */
export function calculateAliasSuggestion(
  maskedCommands: string[],
  normalizedCommands: string[],
  installedExecutables: Set<string>,
  historyCommandNames: Set<string>,
): AliasSuggestionResult | null {
  // 1. 후보 필터링: 길이, [MASKED], 줄바꿈 제외
  const candidateIndices: number[] = [];
  for (let i = 0; i < maskedCommands.length; i++) {
    const cmd = maskedCommands[i];
    if (cmd.length < MIN_LENGTH) continue;
    if (cmd.includes(MASKED_TOKEN)) continue;
    if (cmd.includes('\n')) continue;
    candidateIndices.push(i);
  }

  if (candidateIndices.length === 0) return null;

  // 2. 횟수 집계 (가린 명령어 기준)
  const counts = new Map<string, { count: number; firstIndex: number }>();
  for (const idx of candidateIndices) {
    const cmd = maskedCommands[idx];
    const existing = counts.get(cmd);
    if (existing) {
      existing.count++;
    } else {
      counts.set(cmd, { count: 1, firstIndex: idx });
    }
  }

  // 3. 10회 이상만
  const frequent = [...counts.entries()].filter(([_, v]) => v.count >= MIN_COUNT);
  if (frequent.length === 0) return null;

  // 4. 점수 계산 및 정렬 (점수 → 횟수 → 사전순)
  const scored = frequent.map(([cmd, v]) => ({
    cmd,
    count: v.count,
    firstIndex: v.firstIndex,
    score: cmd.length * v.count,
  }));

  scored.sort((a, b) => {
    if (b.score !== a.score) return b.score - a.score;
    if (b.count !== a.count) return b.count - a.count;
    return a.cmd.localeCompare(b.cmd);
  });

  const best = scored[0];
  const normalizedCommand = normalizedCommands[best.firstIndex];

  // 5. 단축키 이름 생성
  const aliasName = generateAliasName(
    normalizedCommand,
    installedExecutables,
    historyCommandNames,
  );

  // 6. alias 설정 줄 생성
  const aliasLine = formatAliasLine(aliasName, best.cmd);

  return {
    payload: {
      command: normalizedCommand,
      count: best.count,
      length: best.cmd.length,
      suggestedAlias: aliasName,
    },
    local: {
      originalCommand: best.cmd,
      aliasLine,
    },
  };
}

/**
 * alias 설정 줄을 생성한다.
 * 명령어 안의 ' 를 '\'' 로 이스케이프.
 */
export function formatAliasLine(alias: string, command: string): string {
  // echo 'hello' → echo '\''hello'\''
  const escaped = command.replace(/'/g, "'\\''");
  return `alias ${alias}='${escaped}'`;
}

export interface ShellConfigInfo {
  shell: 'zsh' | 'bash';
  file: string;
  hint: string;
  sourceCommand: string;
}

/**
 * 셸 설정 파일 안내 정보를 생성한다.
 *
 * @param detectedShell - 2단계에서 감지한 셸 종류
 * @param platform - 운영체제 (기본: process.platform)
 */
export function getShellConfigInfo(
  detectedShell: 'zsh' | 'bash',
  platform: string = process.platform,
): ShellConfigInfo {
  if (detectedShell === 'zsh') {
    return {
      shell: 'zsh',
      file: '~/.zshrc',
      hint: '아래 줄을 ~/.zshrc에 추가하세요:',
      sourceCommand: 'source ~/.zshrc',
    };
  }

  // bash: macOS는 ~/.bash_profile, Linux는 ~/.bashrc
  const isMacOS = platform === 'darwin';
  const file = isMacOS ? '~/.bash_profile' : '~/.bashrc';

  return {
    shell: 'bash',
    file,
    hint: `아래 줄을 ${file}에 추가하세요:`,
    sourceCommand: `source ${file}`,
  };
}
