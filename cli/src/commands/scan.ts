/**
 * shellwrap scan 명령어
 *
 * 셸 히스토리를 읽고, 민감 정보를 가리고, 정규화하여 결과 파일로 저장한다.
 */

import * as fs from 'node:fs';
import * as path from 'node:path';
import { Command } from 'commander';
import { readHistory, HistoryFileNotFoundError } from '../history/index.js';
import type { ShellType } from '../history/index.js';
import { maskCommands } from '../mask/index.js';
import { normalizeCommand, NORMALIZER_VERSION } from '../normalize/index.js';

/** 결과 파일 형식 */
interface ScanResult {
  /** 셸 종류 */
  shell: ShellType;
  /** 사용자 시간대 (IANA 형식) */
  timezone: string;
  /** 정규화 버전 */
  normalizerVersion: number;
  /** 요약 */
  summary: {
    /** 분석한 명령어 줄 수 */
    totalLines: number;
    /** 건너뛴 줄 수 (파싱 실패 등) */
    skippedLines: number;
    /** 실행 시각이 있는 줄 수 */
    timedLines: number;
    /** 가린 항목 수 */
    maskedItems: number;
    /** 규칙별 가린 항목 수 */
    maskedByRule: Record<string, number>;
  };
  /** 정리된 명령어 목록 */
  commands: Array<{
    /** 정규화된 명령어 */
    normalized: string;
    /** 실행 시각 (Unix timestamp, 없으면 null) */
    timestamp: number | null;
  }>;
}

export const scanCommand = new Command('scan')
  .description('Scan shell history, mask sensitive info, and save normalized result')
  .option('-f, --file <path>', 'Path to history file')
  .option('-s, --shell <type>', 'Shell type (bash or zsh)')
  .option('-o, --out <file>', 'Output file path', 'shellwrap-result.json')
  .action((options: { file?: string; shell?: string; out: string }) => {
    try {
      // 셸 타입 검증
      let shell: ShellType | undefined;
      if (options.shell) {
        if (options.shell !== 'bash' && options.shell !== 'zsh') {
          console.error(`지원하지 않는 셸입니다: ${options.shell}`);
          console.error('bash 또는 zsh만 지원합니다.');
          process.exit(1);
        }
        shell = options.shell;
      }

      // 1. 기록 읽기
      const historyResult = readHistory({
        file: options.file,
        shell,
      });

      // 2. 민감 정보 가리기
      const commands = historyResult.entries.map((e) => e.command);
      const maskResult = maskCommands(commands);

      // 3. 정규화
      const normalizedCommands = maskResult.results.map((r, i) => {
        const normalized = normalizeCommand(r.masked);
        return {
          normalized: normalized.normalized,
          timestamp: historyResult.entries[i].timestamp,
        };
      });

      // 결과 조립
      const result: ScanResult = {
        shell: historyResult.shell,
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
        normalizerVersion: NORMALIZER_VERSION,
        summary: {
          totalLines: historyResult.summary.totalLines,
          skippedLines: historyResult.summary.skippedLines,
          timedLines: historyResult.summary.timedLines,
          maskedItems: maskResult.summary.totalMatches,
          maskedByRule: maskResult.summary.byRule,
        },
        commands: normalizedCommands,
      };

      // 결과 파일 저장
      const outPath = path.resolve(options.out);
      fs.writeFileSync(outPath, JSON.stringify(result, null, 2), 'utf-8');

      // 터미널에 요약 출력
      console.log('✓ 분석 완료\n');
      console.log(`셸: ${result.shell}`);
      console.log(`읽은 줄 수: ${result.summary.totalLines.toLocaleString()}`);
      console.log(`건너뛴 줄 수: ${result.summary.skippedLines.toLocaleString()}`);
      console.log(`시각 있는 줄 수: ${result.summary.timedLines.toLocaleString()}`);
      console.log(`가린 항목 수: ${result.summary.maskedItems.toLocaleString()}`);

      if (Object.keys(result.summary.maskedByRule).length > 0) {
        console.log('\n규칙별 가린 항목:');
        for (const [rule, count] of Object.entries(result.summary.maskedByRule)) {
          console.log(`  - ${rule}: ${count.toLocaleString()}`);
        }
      }

      console.log(`\n결과 파일: ${outPath}`);
    } catch (error) {
      if (error instanceof HistoryFileNotFoundError) {
        console.error(error.message);
        process.exit(1);
      }
      throw error;
    }
  });
