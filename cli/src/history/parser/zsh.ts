/**
 * Zsh 히스토리 파서
 *
 * 형식:
 * - 기본: 한 줄에 명령어 하나
 * - 확장 히스토리: `: 1700000000:0;명령어`
 *
 * 여러 줄 명령어:
 * - 확장 형식: ^: \d+:\d+; 로 시작하는 줄이 새 명령어, 그 외는 앞 명령어에 연결
 * - 기본 형식: 줄 끝 \ 로 이어지는 줄
 */

import type { HistoryEntry } from '../types.js';

/** zsh 확장 히스토리 패턴 */
const EXTENDED_PATTERN = /^: (\d+):\d+;(.*)$/;

export interface ZshParseResult {
  entries: HistoryEntry[];
  skippedLines: number;
}

export function parseZshHistory(content: string): ZshParseResult {
  const lines = content.split('\n');
  const entries: HistoryEntry[] = [];
  let skippedLines = 0;

  // 첫 번째 패스: 확장 형식인지 판단
  const isExtended = lines.some((line) => EXTENDED_PATTERN.test(line));

  if (isExtended) {
    // 확장 형식: ^: \d+:\d+; 로 시작하는 줄이 새 명령어
    let currentEntry: { timestamp: number; command: string; lineNumber: number } | null = null;

    for (let i = 0; i < lines.length; i++) {
      const line = lines[i];
      const match = line.match(EXTENDED_PATTERN);

      if (match) {
        // 이전 명령어 저장
        if (currentEntry) {
          const command = currentEntry.command.trim();
          if (command) {
            entries.push({
              command,
              timestamp: currentEntry.timestamp,
              lineNumber: currentEntry.lineNumber,
            });
          }
        }

        // 새 명령어 시작
        currentEntry = {
          timestamp: parseInt(match[1], 10),
          command: match[2],
          lineNumber: i + 1,
        };
      } else if (currentEntry) {
        // 이전 명령어에 줄바꿈으로 연결
        currentEntry.command += '\n' + line;
      } else if (line.trim()) {
        // 확장 형식 파일인데 패턴에 맞지 않는 첫 줄
        skippedLines++;
      }
    }

    // 마지막 명령어 저장
    if (currentEntry) {
      const command = currentEntry.command.trim();
      if (command) {
        entries.push({
          command,
          timestamp: currentEntry.timestamp,
          lineNumber: currentEntry.lineNumber,
        });
      }
    }
  } else {
    // 기본 형식: 줄 끝 \ 로 이어지는 줄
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
      skippedLines++;
    }
  }

  return { entries, skippedLines };
}
