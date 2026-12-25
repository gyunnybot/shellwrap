/**
 * Bash 히스토리 파서
 *
 * 형식:
 * - 기본: 한 줄에 명령어 하나
 * - HISTTIMEFORMAT: #1700000000 (10자리 숫자) 줄 다음에 명령어
 *
 * 여러 줄 명령어:
 * - 시각 있는 형식: #시각 줄부터 다음 #시각 줄 전까지
 * - 시각 없는 형식: 줄 끝 \ 로 이어지는 줄
 */

import type { HistoryEntry } from '../types.js';

/** 10자리 숫자 시각 패턴 */
const TIMESTAMP_PATTERN = /^#(\d{10})$/;

export interface BashParseResult {
  entries: HistoryEntry[];
  skippedLines: number;
}

export function parseBashHistory(content: string): BashParseResult {
  const lines = content.split('\n');
  const entries: HistoryEntry[] = [];
  let skippedLines = 0;

  // 첫 번째 패스: 시각 형식인지 판단
  const hasTimestamps = lines.some((line) => TIMESTAMP_PATTERN.test(line));

  if (hasTimestamps) {
    // 시각 있는 형식: #시각 줄부터 다음 #시각 줄 전까지
    let currentTimestamp: number | null = null;
    let currentCommand: string[] = [];
    let currentLineNumber = 0;

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];
      const timestampMatch = line.match(TIMESTAMP_PATTERN);

      if (timestampMatch) {
        // 이전 명령어 저장
        if (currentCommand.length > 0) {
          const command = currentCommand.join('\n').trim();
          if (command) {
            entries.push({
              command,
              timestamp: currentTimestamp,
              lineNumber: currentLineNumber,
            });
          }
        }

        // 새 명령어 시작
        currentTimestamp = parseInt(timestampMatch[1], 10);
        currentCommand = [];
        currentLineNumber = i + 2; // 다음 줄이 명령어 시작
      } else if (line.trim() || currentCommand.length > 0) {
        // 빈 줄이 아니거나, 이미 명령어가 시작됐으면 추가
        currentCommand.push(line);
      }
    }

    // 마지막 명령어 저장
    if (currentCommand.length > 0) {
      const command = currentCommand.join('\n').trim();
      if (command) {
        entries.push({
          command,
          timestamp: currentTimestamp,
          lineNumber: currentLineNumber,
        });
      }
    }
  } else {
    // 시각 없는 형식: 줄 끝 \ 로 이어지는 줄
    let currentCommand = '';
    let currentLineNumber = 1;
    let isMultiline = false;

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];

      if (!isMultiline) {
        currentLineNumber = i + 1;
      }

      if (line.endsWith('\\')) {
        // 다음 줄로 이어짐
        currentCommand += line.slice(0, -1) + '\n';
        isMultiline = true;
      } else {
        currentCommand += line;
        const trimmed = currentCommand.trim();

        if (trimmed) {
          entries.push({
            command: trimmed,
            timestamp: null,
            lineNumber: currentLineNumber,
          });
        }

        currentCommand = '';
        isMultiline = false;
      }
    }

    // 마지막 줄이 \ 로 끝났으면 (불완전한 명령어)
    if (currentCommand.trim()) {
      entries.push({
        command: currentCommand.trim(),
        timestamp: null,
        lineNumber: currentLineNumber,
      });
      skippedLines++; // 불완전한 명령어로 처리
    }
  }

  return { entries, skippedLines };
}
