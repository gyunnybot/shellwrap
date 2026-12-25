/**
 * shellwrap scan 명령어
 *
 * 셸 히스토리를 읽고 요약을 출력한다.
 * 추후 민감 정보 가리기, 업로드 확인 등의 기능이 추가될 예정.
 */

import { Command } from 'commander';
import { readHistory, HistoryFileNotFoundError } from '../history/index.js';
import type { ShellType } from '../history/index.js';

export const scanCommand = new Command('scan')
  .description('Scan shell history and show summary')
  .option('-f, --file <path>', 'Path to history file')
  .option('-s, --shell <type>', 'Shell type (bash or zsh)')
  .action((options: { file?: string; shell?: string }) => {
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

      const result = readHistory({
        file: options.file,
        shell,
      });

      // 요약 출력
      console.log(`셸: ${result.shell}`);
      console.log(`읽은 명령어 수: ${result.summary.totalLines.toLocaleString()}`);
      console.log(`건너뛴 줄 수: ${result.summary.skippedLines.toLocaleString()}`);
      console.log(`시각 있는 명령어 수: ${result.summary.timedLines.toLocaleString()}`);
    } catch (error) {
      if (error instanceof HistoryFileNotFoundError) {
        console.error(error.message);
        process.exit(1);
      }
      throw error;
    }
  });
