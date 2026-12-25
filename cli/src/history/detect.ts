/**
 * 셸 종류 및 히스토리 파일 탐지
 */

import * as fs from 'node:fs';
import * as os from 'node:os';
import * as path from 'node:path';
import type { ShellType, ReadHistoryOptions } from './types.js';

export interface DetectResult {
  shell: ShellType;
  filePath: string;
}

export class HistoryFileNotFoundError extends Error {
  constructor(public readonly searchedPaths: string[]) {
    super(
      `히스토리 파일을 찾을 수 없습니다.\n찾아본 경로:\n${searchedPaths.map((p) => `  - ${p}`).join('\n')}`
    );
    this.name = 'HistoryFileNotFoundError';
  }
}

/**
 * 셸 종류와 히스토리 파일 경로를 탐지
 *
 * 우선순위:
 * 1. --file, --shell 옵션
 * 2. $HISTFILE 환경 변수
 * 3. $SHELL로 셸 판단 → 기본 경로
 * 4. ~/.zsh_history, ~/.bash_history 중 존재하는 파일
 */
export function detectHistoryFile(options: ReadHistoryOptions = {}): DetectResult {
  const home = os.homedir();
  const searchedPaths: string[] = [];

  // 1. --file, --shell 옵션
  if (options.file) {
    const filePath = options.file.startsWith('~')
      ? path.join(home, options.file.slice(1))
      : options.file;

    if (!fs.existsSync(filePath)) {
      throw new HistoryFileNotFoundError([filePath]);
    }

    const shell = options.shell ?? detectShellFromPath(filePath);
    return { shell, filePath };
  }

  // 2. $HISTFILE 환경 변수
  const histfile = process.env.HISTFILE;
  if (histfile) {
    const filePath = histfile.startsWith('~')
      ? path.join(home, histfile.slice(1))
      : histfile;

    if (fs.existsSync(filePath)) {
      const shell = options.shell ?? detectShellFromPath(filePath);
      return { shell, filePath };
    }
    searchedPaths.push(filePath);
  }

  // 3. $SHELL로 셸 판단 → 기본 경로
  const shellEnv = process.env.SHELL || '';
  const detectedShell = options.shell ?? detectShellFromEnv(shellEnv);

  if (detectedShell) {
    const defaultPath = getDefaultHistoryPath(detectedShell, home);
    if (fs.existsSync(defaultPath)) {
      return { shell: detectedShell, filePath: defaultPath };
    }
    searchedPaths.push(defaultPath);
  }

  // 4. 존재하는 파일로 판단
  const fallbackPaths = [
    { shell: 'zsh' as ShellType, path: path.join(home, '.zsh_history') },
    { shell: 'bash' as ShellType, path: path.join(home, '.bash_history') },
  ];

  for (const { shell, path: filePath } of fallbackPaths) {
    if (!searchedPaths.includes(filePath)) {
      if (fs.existsSync(filePath)) {
        return { shell, filePath };
      }
      searchedPaths.push(filePath);
    }
  }

  throw new HistoryFileNotFoundError(searchedPaths);
}

function detectShellFromEnv(shellEnv: string): ShellType | null {
  if (shellEnv.endsWith('/zsh') || shellEnv.endsWith('/zsh-5.9')) {
    return 'zsh';
  }
  if (shellEnv.endsWith('/bash')) {
    return 'bash';
  }
  return null;
}

function detectShellFromPath(filePath: string): ShellType {
  const basename = path.basename(filePath).toLowerCase();
  if (basename.includes('zsh')) {
    return 'zsh';
  }
  if (basename.includes('bash')) {
    return 'bash';
  }
  // 기본값: zsh (macOS 기본)
  return 'zsh';
}

function getDefaultHistoryPath(shell: ShellType, home: string): string {
  return shell === 'zsh'
    ? path.join(home, '.zsh_history')
    : path.join(home, '.bash_history');
}
