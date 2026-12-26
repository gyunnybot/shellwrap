/**
 * 명령어 설치 여부 확인
 *
 * 사용자 셸 히스토리의 명령어 이름이 시스템에 설치되어 있는지 확인한다.
 * 오타 카드(카드 4)와 단축키 이름 충돌 확인(카드 6)에 사용.
 *
 * 보안: 셸 실행 없이 파일 시스템만 확인한다.
 * - exec(), spawn() 등 사용 금지
 * - PATH 디렉토리의 파일 목록을 직접 읽음
 */

import * as fs from 'node:fs/promises';
import * as path from 'node:path';
import { SHELL_BUILTINS } from './shell-builtins.js';

export interface CommandCheckResult {
  /**
   * 시스템에 설치된 실행 파일 이름 집합
   * 셸 내장 명령은 포함하지 않음 (별도로 SHELL_BUILTINS 참조)
   * 5단계(단축키 이름 충돌 확인)에서 재사용
   */
  installedExecutables: Set<string>;

  /**
   * 설치되지 않은 명령어 이름 목록
   * 셸 내장 명령과 경로 형태는 제외됨
   */
  notInstalledCommands: string[];
}

/**
 * 확인 대상에서 제외할 이름인지 판단
 */
function shouldSkipCheck(name: string): boolean {
  // 빈 문자열
  if (!name || name.trim() === '') return true;

  // 경로 형태: 이름에 / 포함
  if (name.includes('/')) return true;

  // 정규화된 플레이스홀더
  if (name.startsWith('<') && name.endsWith('>')) return true;

  return false;
}

/**
 * PATH 환경 변수의 모든 디렉토리에서 실행 파일 이름을 수집한다.
 *
 * @returns 설치된 실행 파일 이름 집합
 */
async function collectInstalledExecutables(): Promise<Set<string>> {
  const installed = new Set<string>();
  const pathEnv = process.env.PATH || '';
  const pathDirs = pathEnv.split(path.delimiter).filter(Boolean);

  // 각 PATH 디렉토리의 파일 목록을 읽음
  const readPromises = pathDirs.map(async (dir) => {
    try {
      const entries = await fs.readdir(dir, { withFileTypes: true });

      for (const entry of entries) {
        // 일반 파일 또는 심볼릭 링크만 (디렉토리 제외)
        if (!entry.isFile() && !entry.isSymbolicLink()) continue;

        // 실행 권한 확인
        const fullPath = path.join(dir, entry.name);
        try {
          await fs.access(fullPath, fs.constants.X_OK);
          installed.add(entry.name);
        } catch {
          // 실행 권한 없음 - 무시
        }
      }
    } catch {
      // 디렉토리 읽기 실패 (존재하지 않음, 권한 없음 등) - 건너뜀
    }
  });

  await Promise.all(readPromises);
  return installed;
}

/**
 * 명령어 이름 목록의 설치 여부를 확인한다.
 *
 * @param commandNames - 히스토리에서 추출한 명령어 이름들
 * @returns 설치된/안 된 명령어 분류 결과
 *
 * 확인 순서:
 * 1. 경로 형태(/포함) 또는 플레이스홀더 → 확인 대상 제외
 * 2. 셸 내장 명령/예약어 → 설치됨 (notInstalledCommands에서 제외)
 * 3. PATH에 실행 파일 존재 → 설치됨
 * 4. 그 외 → 설치 안 됨
 */
export async function checkCommands(
  commandNames: string[]
): Promise<CommandCheckResult> {
  // 1. PATH에서 설치된 실행 파일 목록 수집 (1회)
  const installedExecutables = await collectInstalledExecutables();

  // 2. 중복 제거
  const unique = [...new Set(commandNames)];

  // 3. 각 명령어 분류
  const notInstalledCommands: string[] = [];

  for (const name of unique) {
    // 확인 대상 제외
    if (shouldSkipCheck(name)) continue;

    // 셸 내장 명령/예약어 → 설치됨으로 간주
    if (SHELL_BUILTINS.has(name)) continue;

    // PATH에 있는지 확인
    if (installedExecutables.has(name)) continue;

    // 미설치
    notInstalledCommands.push(name);
  }

  return { installedExecutables, notInstalledCommands };
}

// 테스트용 export
export { shouldSkipCheck as _shouldSkipCheck, collectInstalledExecutables as _collectInstalledExecutables };
