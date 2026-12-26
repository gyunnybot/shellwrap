/**
 * shellwrap upload 명령어
 *
 * 셸 히스토리를 분석하고 서버에 업로드한다.
 * --dry-run: 확인 화면과 요청 본문 요약만 보여주고 종료
 */

import * as readline from 'node:readline';
import { Command } from 'commander';
import { readHistory, HistoryFileNotFoundError } from '../history/index.js';
import type { ShellType } from '../history/index.js';
import { maskCommands } from '../mask/index.js';
import { normalizeCommand, NORMALIZER_VERSION } from '../normalize/index.js';
import { checkCommands } from '../system/command-checker.js';
import { calculateAliasSuggestion, getShellConfigInfo } from '../alias/alias-suggestion.js';
import type { AliasSuggestionResult } from '../alias/alias-suggestion.js';

/** 최대 업로드 크기 (10MB) */
const MAX_UPLOAD_SIZE = 10 * 1024 * 1024;

/** API 요청 본문 형식 (api-spec.md 기준) */
interface UploadRequestBody {
  shell: ShellType;
  timezone: string;
  normalizerVersion: number;
  summary: {
    totalLines: number;
    skippedLines: number;
    timedLines: number;
    maskedItems: number;
    maskedByRule: Record<string, number>;
  };
  commands: Array<{
    normalized: string;
    timestamp: number | null;
  }>;
  notInstalledCommands: string[];
  alias: {
    command: string;
    count: number;
    length: number;
    suggestedAlias: string;
  } | null;
}

/** 업로드 명령 옵션 */
interface UploadOptions {
  file?: string;
  shell?: string;
  dryRun?: boolean;
  yes?: boolean;
  showSample?: boolean;
}

/** 터미널인지 확인 */
function isTTY(): boolean {
  return process.stdin.isTTY === true && process.stdout.isTTY === true;
}

/** 사용자에게 y/n 질문 */
async function askConfirmation(question: string): Promise<boolean> {
  const rl = readline.createInterface({
    input: process.stdin,
    output: process.stdout,
  });

  return new Promise((resolve) => {
    rl.question(question, (answer) => {
      rl.close();
      resolve(answer.toLowerCase() === 'y' || answer.toLowerCase() === 'yes');
    });
  });
}

/** 바이트 크기를 읽기 쉬운 형식으로 */
function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

/** 숫자에 천 단위 쉼표 */
function formatNumber(n: number): string {
  return n.toLocaleString();
}

/** 확인 화면 출력 */
function printConfirmationScreen(
  body: UploadRequestBody,
  bodySize: number,
  aliasResult: AliasSuggestionResult | null,
  options: UploadOptions
): void {
  console.log('\n╭─────────────────────────────────────────────╮');
  console.log('│         셸 히스토리 업로드 확인            │');
  console.log('╰─────────────────────────────────────────────╯\n');

  // 기본 정보
  console.log(`셸: ${body.shell}`);
  console.log(`읽은 명령어: ${formatNumber(body.summary.totalLines)}줄`);
  console.log(`시각 있는 명령어: ${formatNumber(body.summary.timedLines)}줄`);
  console.log(`시간대: ${body.timezone}`);

  // 가린 항목
  console.log(`\n✔ ${formatNumber(body.summary.maskedItems)}개 항목을 가렸어요`);
  if (Object.keys(body.summary.maskedByRule).length > 0) {
    for (const [rule, count] of Object.entries(body.summary.maskedByRule)) {
      console.log(`  - ${rule}: ${formatNumber(count)}`);
    }
  }

  // 무엇을 보내고 무엇을 보내지 않는지
  console.log('\n───────────────────────────────────────────────');
  console.log('서버로 보내는 것:');
  console.log('  ✓ 정리된 명령어 (인자는 <PATH>, <ARG>로 변환)');
  console.log('  ✓ 실행 시각 (있는 경우)');
  console.log('  ✓ 가린 항목 수 등 요약 정보');
  console.log('\n서버로 보내지 않는 것:');
  console.log('  ✗ 원래 명령어');
  console.log('  ✗ 가려진 비밀번호, API 키 등');
  console.log('  ✗ 파일 경로와 인자 내용');
  console.log('  ✗ 단축키 설정 줄 (실제 경로 포함)');
  console.log('───────────────────────────────────────────────');

  // 보관 안내
  console.log('\n📌 결과는 7일 뒤 자동 삭제됩니다.');
  console.log('   shellwrap delete <id> 로 바로 지울 수 있어요.');

  // 단축키 추천 (있으면)
  if (aliasResult) {
    const shellConfig = getShellConfigInfo(body.shell);
    console.log('\n💡 단축키 추천 (업로드 후 터미널에 표시):');
    console.log(`   ${aliasResult.local.originalCommand}`);
    console.log(`   → ${aliasResult.payload.suggestedAlias}`);
    console.log(`   ${aliasResult.local.aliasLine}`);
    console.log(`   위 줄을 ${shellConfig.file}에 추가하면 됩니다.`);
  }

  // 샘플 (--show-sample)
  if (options.showSample) {
    console.log('\n───────────────────────────────────────────────');
    console.log('정리된 명령어 예시 (5개):');
    const samples = body.commands.slice(0, 5);
    for (const cmd of samples) {
      console.log(`  $ ${cmd.normalized}`);
    }
    if (body.commands.length > 5) {
      console.log(`  ... 외 ${formatNumber(body.commands.length - 5)}개`);
    }
  }

  console.log('');
}

/** dry-run 요약 출력 */
function printDryRunSummary(body: UploadRequestBody, bodySize: number): void {
  console.log('\n───────────────────────────────────────────────');
  console.log('--dry-run: 요청 본문 요약 (서버로 보내지 않음)');
  console.log('───────────────────────────────────────────────');
  console.log(`본문 크기: ${formatBytes(bodySize)}`);
  console.log(`명령어 수: ${formatNumber(body.commands.length)}`);
  console.log(`미설치 명령어 수: ${formatNumber(body.notInstalledCommands.length)}`);
  console.log(`단축키 후보: ${body.alias ? '있음' : '없음'}`);
  console.log('');
}

export const uploadCommand = new Command('upload')
  .description('Upload shell history for analysis')
  .option('-f, --file <path>', 'Path to history file')
  .option('-s, --shell <type>', 'Shell type (bash or zsh)')
  .option('--dry-run', 'Show summary without uploading')
  .option('-y, --yes', 'Skip confirmation prompt')
  .option('--show-sample', 'Show sample of normalized commands')
  .action(async (options: UploadOptions) => {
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
      console.log('셸 히스토리 읽는 중...');
      const historyResult = readHistory({
        file: options.file,
        shell,
      });

      // 최소 줄 수 확인
      if (historyResult.entries.length < 100) {
        console.error(`\n기록이 너무 적어요. (${historyResult.entries.length}줄)`);
        console.error('최소 100줄 이상의 기록이 필요합니다.');
        process.exit(1);
      }

      // 2. 민감 정보 가리기
      console.log('민감 정보 가리는 중...');
      const commands = historyResult.entries.map((e) => e.command);
      const maskResult = maskCommands(commands);

      // 3. 정규화
      console.log('명령어 정리하는 중...');
      const normalizedCommands = maskResult.results.map((r, i) => {
        const normalized = normalizeCommand(r.masked);
        return {
          normalized: normalized.normalized,
          timestamp: historyResult.entries[i].timestamp,
        };
      });

      // 4. 명령어 설치 여부 확인 (오타 카드용)
      console.log('명령어 확인하는 중...');
      // 각 명령어의 첫 번째 단어(명령어 이름) 추출
      const commandNames = normalizedCommands.map((cmd) => {
        const firstWord = cmd.normalized.split(/\s+/)[0];
        return firstWord || '';
      });
      const checkResult = await checkCommands(commandNames);

      // 5. 단축키 후보 계산 (카드 6)
      console.log('단축키 후보 찾는 중...');
      // 히스토리 명령어 이름 집합 (충돌 방지)
      const historyCommandNames = new Set(commandNames.filter((n) => n && !n.includes('/')));
      const maskedCommandStrings = maskResult.results.map((r) => r.masked);
      const normalizedStrings = normalizedCommands.map((c) => c.normalized);
      const aliasResult = calculateAliasSuggestion(
        maskedCommandStrings,
        normalizedStrings,
        checkResult.installedExecutables,
        historyCommandNames
      );

      // 6. 요청 본문 조립
      const requestBody: UploadRequestBody = {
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
        notInstalledCommands: checkResult.notInstalledCommands,
        alias: aliasResult ? aliasResult.payload : null,
      };

      // 7. 크기 확인
      const bodyJson = JSON.stringify(requestBody);
      const bodySize = Buffer.byteLength(bodyJson, 'utf-8');

      if (bodySize > MAX_UPLOAD_SIZE) {
        console.error(`\n요청 본문이 너무 큽니다: ${formatBytes(bodySize)}`);
        console.error(`최대 ${formatBytes(MAX_UPLOAD_SIZE)}까지 업로드할 수 있습니다.`);
        console.error('히스토리 파일이 너무 크면 오래된 기록을 정리해 보세요.');
        process.exit(1);
      }

      // 8. 확인 화면 출력
      printConfirmationScreen(requestBody, bodySize, aliasResult, options);

      // 9. dry-run이면 요약만 출력하고 종료
      if (options.dryRun) {
        printDryRunSummary(requestBody, bodySize);
        process.exit(0);
      }

      // 10. TTY 확인
      if (!isTTY()) {
        if (!options.yes) {
          console.log('터미널이 아닌 환경입니다.');
          console.log('--yes 옵션을 사용하거나 터미널에서 실행하세요.');
          process.exit(1);
        }
      }

      // 11. 사용자 확인
      if (!options.yes) {
        const confirmed = await askConfirmation('업로드할까요? (y/n) ');
        if (!confirmed) {
          console.log('\n업로드를 취소했습니다.');
          process.exit(0);
        }
      }

      // 12. 업로드 (6단계에서 구현)
      console.log('\n⏳ 업로드 기능은 6단계에서 구현됩니다.');
      console.log('--dry-run 으로 요청 본문을 확인할 수 있습니다.');

    } catch (error) {
      if (error instanceof HistoryFileNotFoundError) {
        console.error(error.message);
        process.exit(1);
      }
      throw error;
    }
  });
