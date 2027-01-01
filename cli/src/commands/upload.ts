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
import { uploadHistory, getStatus, getApiUrl } from '../api/client.js';
import { ApiError, NetworkError } from '../api/types.js';
import { addUpload } from '../storage/uploads.js';
import { createSpinner } from '../util/spinner.js';

/** 최대 업로드 크기 (10MB) */
const MAX_UPLOAD_SIZE = 10 * 1024 * 1024;

/** 폴링 설정 가져오기 (환경 변수로 덮어쓸 수 있음) */
function getPollingConfig() {
  return {
    interval: parseInt(process.env.SHELLWRAP_POLL_INTERVAL || '2000', 10),
    maxDuration: parseInt(process.env.SHELLWRAP_POLL_MAX_DURATION || '60000', 10),
  };
}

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

  // 단축키 추천 미리보기 (있으면)
  if (aliasResult) {
    console.log('\n💡 단축키 추천이 있어요 (업로드 완료 후 표시)');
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

/** 단축키 안내 출력 */
function printAliasInfo(aliasResult: AliasSuggestionResult, shell: ShellType): void {
  const shellConfig = getShellConfigInfo(shell);
  console.log('\n───────────────────────────────────────────────');
  console.log('💡 단축키 추천');
  console.log('───────────────────────────────────────────────');
  console.log(`자주 쓰는 명령어: ${aliasResult.local.originalCommand}`);
  console.log(`추천 단축키: ${aliasResult.payload.suggestedAlias}`);
  console.log(`\n아래 줄을 ${shellConfig.file}에 추가하세요:\n`);
  console.log(`  ${aliasResult.local.aliasLine}`);
  console.log(`\n적용하려면: ${shellConfig.sourceCommand}`);
  console.log('───────────────────────────────────────────────');
}

/** API 에러 메시지 변환 */
function getApiErrorMessage(error: ApiError): string {
  switch (error.statusCode) {
    case 400:
      return '요청 형식이 잘못되었어요. CLI를 최신 버전으로 업데이트해 보세요.';
    case 413:
      return '히스토리가 너무 커서 업로드할 수 없어요. 오래된 기록을 정리해 보세요.';
    case 422:
      // insufficient_data - CLI가 확인했어야 하지만 서버 안전장치
      return '기록이 너무 적어요 (최소 100줄 필요). CLI를 최신 버전으로 업데이트해 보세요.';
    case 429:
      return '요청이 너무 많아요. 잠시 후 다시 시도하세요.';
    default:
      return `서버 오류가 발생했어요. (${error.statusCode}: ${error.message})`;
  }
}

/** sleep 함수 */
function sleep(ms: number): Promise<void> {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

/** 폴링 루프 */
async function pollStatus(
  id: string,
  url: string,
  spinner: ReturnType<typeof createSpinner>
): Promise<{ status: 'completed' | 'failed' | 'timeout'; error?: string }> {
  const startTime = Date.now();
  let pollCount = 0;
  const pollingConfig = getPollingConfig();

  // Ctrl+C 핸들러 설정
  let interrupted = false;
  const sigintHandler = () => {
    interrupted = true;
  };
  process.on('SIGINT', sigintHandler);

  try {
    while (Date.now() - startTime < pollingConfig.maxDuration) {
      if (interrupted) {
        spinner.stop();
        console.log('\n\n중단되었습니다.');
        console.log('링크는 계속 유효해요. 나중에 확인하세요:');
        console.log(`🔗 ${url}`);
        process.exit(0);
      }

      try {
        const status = await getStatus(id);
        pollCount++;

        if (status.status === 'completed') {
          return { status: 'completed' };
        }

        if (status.status === 'failed') {
          return { status: 'failed', error: status.error };
        }

        // pending - 계속 대기
        spinner.update(`분석 중... (${pollCount})`);
      } catch (error) {
        // 네트워크 에러는 무시하고 계속 폴링
        if (!(error instanceof NetworkError)) {
          throw error;
        }
      }

      await sleep(pollingConfig.interval);
    }

    // 타임아웃
    return { status: 'timeout' };
  } finally {
    process.removeListener('SIGINT', sigintHandler);
  }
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

      // 최소 줄 수 확인 (1.6 전체 최소 조건)
      if (historyResult.entries.length < 100) {
        console.error(`\n기록이 너무 적어요 (현재 ${historyResult.entries.length}줄, 최소 100줄)`);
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
      const commandNames = normalizedCommands.map((cmd) => {
        const firstWord = cmd.normalized.split(/\s+/)[0];
        return firstWord || '';
      });
      const checkResult = await checkCommands(commandNames);

      // 5. 단축키 후보 계산 (카드 6)
      console.log('단축키 후보 찾는 중...');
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

      // 12. 업로드
      console.log('\n업로드 중...');

      let uploadResponse;
      try {
        uploadResponse = await uploadHistory(bodyJson);
      } catch (error) {
        if (error instanceof ApiError) {
          console.error(`\n❌ ${getApiErrorMessage(error)}`);
          process.exit(1);
        }
        if (error instanceof NetworkError) {
          console.error('\n❌ 서버에 연결할 수 없어요.');
          console.error(`   서버 주소: ${getApiUrl()}`);
          console.error('   인터넷 연결을 확인하고 다시 시도하세요.');
          process.exit(1);
        }
        throw error;
      }

      // 13. 토큰 저장
      addUpload({
        id: uploadResponse.id,
        deleteToken: uploadResponse.deleteToken,
        url: uploadResponse.url,
        createdAt: new Date().toISOString(),
      });

      // 14. 링크 출력
      console.log(`🔗 ${uploadResponse.url}`);

      // 15. 폴링
      const spinner = createSpinner();
      spinner.start('분석 중...');

      const pollResult = await pollStatus(uploadResponse.id, uploadResponse.url, spinner);

      if (pollResult.status === 'completed') {
        spinner.stop(`🎉 분석 완료! 확인해주세요 → ${uploadResponse.url}`);

        // 단축키 안내
        if (aliasResult) {
          printAliasInfo(aliasResult, historyResult.shell);
        }
      } else if (pollResult.status === 'failed') {
        spinner.stop('❌ 분석에 실패했어요.');
        console.error(`   ${pollResult.error || '알 수 없는 오류'}`);
        console.error('   잠시 후 다시 시도하세요: shellwrap upload');
        process.exit(1);
      } else {
        // timeout
        spinner.stop('⏳ 분석이 오래 걸리고 있어요.');
        console.log(`   잠시 후 링크를 열어 확인하세요 → ${uploadResponse.url}`);
      }

    } catch (error) {
      if (error instanceof HistoryFileNotFoundError) {
        console.error(error.message);
        process.exit(1);
      }
      throw error;
    }
  });
