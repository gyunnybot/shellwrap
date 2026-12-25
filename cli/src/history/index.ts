/**
 * 셸 히스토리 읽기 공개 API
 */

import * as fs from 'node:fs';
import type { HistoryResult, ReadHistoryOptions, ShellType } from './types.js';
import { detectHistoryFile, HistoryFileNotFoundError } from './detect.js';
import { unmetafy } from './unmetafy.js';
import { parseBashHistory } from './parser/bash.js';
import { parseZshHistory } from './parser/zsh.js';

export { HistoryFileNotFoundError } from './detect.js';
export type { HistoryEntry, HistoryResult, HistorySummary, ReadHistoryOptions, ShellType } from './types.js';

/**
 * 셸 히스토리 파일을 읽어 파싱
 */
export function readHistory(options: ReadHistoryOptions = {}): HistoryResult {
  const { shell, filePath } = detectHistoryFile(options);

  // 파일 읽기 (바이너리)
  const rawBuffer = fs.readFileSync(filePath);

  // zsh는 metafy 처리
  let content: string;
  let metafySkipped = 0;

  if (shell === 'zsh') {
    const { buffer, truncatedMetaCount } = unmetafy(rawBuffer);
    content = buffer.toString('utf-8');
    metafySkipped = truncatedMetaCount;
  } else {
    content = rawBuffer.toString('utf-8');
  }

  // 파싱
  const { entries, skippedLines } = shell === 'zsh'
    ? parseZshHistory(content)
    : parseBashHistory(content);

  // 요약 계산
  const timedLines = entries.filter((e) => e.timestamp !== null).length;

  return {
    entries,
    shell,
    summary: {
      totalLines: entries.length,
      skippedLines: skippedLines + metafySkipped,
      timedLines,
    },
  };
}

/**
 * 히스토리 파일 경로와 셸 종류만 탐지 (파싱하지 않음)
 */
export function detectHistory(options: ReadHistoryOptions = {}) {
  return detectHistoryFile(options);
}
