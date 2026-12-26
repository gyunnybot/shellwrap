/**
 * 가리기 규칙 평가 스크립트
 *
 * 사용법: npm run eval:masking
 *
 * 측정 지표:
 * - 탐지율 (항목 단위): 비밀 값 전체가 가려진 항목 수 ÷ 전체 비밀 항목 수
 * - 오탐률 (줄 단위): 비밀 값이 없는 줄 중 가려진 줄 수 ÷ 비밀 값이 없는 전체 줄 수
 * - 줄 단위 탐지율: 비밀 값이 있는 줄 중 모든 비밀이 가려진 줄의 비율
 */

import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';
import { maskCommand, MASKED } from '../../../src/mask/index.js';

const __dirname = dirname(fileURLToPath(import.meta.url));

interface TestCase {
  command: string;
  secrets: string[];
  category: string;
}

interface EvalData {
  description: string;
  placeholders: Record<string, string>;
  cases: TestCase[];
}

interface ItemResult {
  case: TestCase;
  expandedCommand: string;
  expandedSecrets: string[];
  maskedCommand: string;
  detected: boolean[];
  allDetected: boolean;
}

interface LineResult {
  case: TestCase;
  expandedCommand: string;
  maskedCommand: string;
  hasSecrets: boolean;
  allSecretsDetected: boolean;
  anyMasked: boolean;
  isFalsePositive: boolean;
}

function expandPlaceholders(text: string, placeholders: Record<string, string>): string {
  let result = text;
  for (const [key, value] of Object.entries(placeholders)) {
    result = result.replaceAll(key, value);
  }
  return result;
}

function runEvaluation(): void {
  // 데이터 로드
  const dataPath = join(__dirname, 'data.json');
  const data: EvalData = JSON.parse(readFileSync(dataPath, 'utf-8'));

  console.log('═══════════════════════════════════════════════════════════════');
  console.log('              가리기 규칙 평가 (Masking Rule Evaluation)');
  console.log('═══════════════════════════════════════════════════════════════\n');

  const itemResults: ItemResult[] = [];
  const lineResults: LineResult[] = [];
  const categoryStats: Record<string, { total: number; withSecrets: number; detected: number; falsePositives: number; totalItems: number; detectedItems: number }> = {};

  for (const testCase of data.cases) {
    // 자리 표시자 치환
    const expandedCommand = expandPlaceholders(testCase.command, data.placeholders);
    const expandedSecrets = testCase.secrets.map(s => expandPlaceholders(s, data.placeholders));

    // 마스킹 적용
    const result = maskCommand(expandedCommand);
    const maskedCommand = result.masked;

    // 비밀 항목별 탐지 여부
    const detected = expandedSecrets.map(secret => {
      // 비밀 값이 마스킹된 결과에 없어야 탐지된 것
      return !maskedCommand.includes(secret);
    });

    const hasSecrets = expandedSecrets.length > 0;
    const allDetected = hasSecrets ? detected.every(d => d) : true;
    const anyMasked = maskedCommand.includes(MASKED);
    const isFalsePositive = !hasSecrets && anyMasked;

    // 항목 결과 저장
    if (hasSecrets) {
      itemResults.push({
        case: testCase,
        expandedCommand,
        expandedSecrets,
        maskedCommand,
        detected,
        allDetected,
      });
    }

    // 줄 결과 저장
    lineResults.push({
      case: testCase,
      expandedCommand,
      maskedCommand,
      hasSecrets,
      allSecretsDetected: allDetected,
      anyMasked,
      isFalsePositive,
    });

    // 범주별 통계
    const cat = testCase.category;
    if (!categoryStats[cat]) {
      categoryStats[cat] = { total: 0, withSecrets: 0, detected: 0, falsePositives: 0, totalItems: 0, detectedItems: 0 };
    }
    categoryStats[cat].total++;
    if (hasSecrets) {
      categoryStats[cat].withSecrets++;
      categoryStats[cat].totalItems += expandedSecrets.length;
      categoryStats[cat].detectedItems += detected.filter(d => d).length;
      if (allDetected) categoryStats[cat].detected++;
    } else if (isFalsePositive) {
      categoryStats[cat].falsePositives++;
    }
  }

  // 통계 계산
  const totalItems = itemResults.flatMap(r => r.expandedSecrets).length;
  const detectedItems = itemResults.flatMap((r, i) =>
    r.expandedSecrets.filter((_, j) => r.detected[j])
  ).length;

  const linesWithSecrets = lineResults.filter(r => r.hasSecrets);
  const linesWithoutSecrets = lineResults.filter(r => !r.hasSecrets);
  const linesAllDetected = linesWithSecrets.filter(r => r.allSecretsDetected);
  const linesFalsePositive = linesWithoutSecrets.filter(r => r.isFalsePositive);

  const detectionRate = totalItems > 0 ? (detectedItems / totalItems * 100) : 100;
  const falsePositiveRate = linesWithoutSecrets.length > 0
    ? (linesFalsePositive.length / linesWithoutSecrets.length * 100) : 0;
  const lineDetectionRate = linesWithSecrets.length > 0
    ? (linesAllDetected.length / linesWithSecrets.length * 100) : 100;

  // 결과 출력
  console.log('📊 전체 결과');
  console.log('───────────────────────────────────────────────────────────────');
  console.log(`총 테스트 줄 수: ${data.cases.length}`);
  console.log(`  - 비밀 값 있는 줄: ${linesWithSecrets.length}`);
  console.log(`  - 비밀 값 없는 줄: ${linesWithoutSecrets.length}`);
  console.log(`총 비밀 항목 수: ${totalItems}`);
  console.log('');

  console.log('┌─────────────────────────┬─────────────────────────────────┐');
  console.log('│ 지표                    │ 결과                            │');
  console.log('├─────────────────────────┼─────────────────────────────────┤');
  console.log(`│ 탐지율 (항목 단위)      │ ${detectionRate.toFixed(1)}% (${detectedItems}/${totalItems})`.padEnd(66) + '│');
  console.log(`│ 오탐률 (줄 단위)        │ ${falsePositiveRate.toFixed(1)}% (${linesFalsePositive.length}/${linesWithoutSecrets.length})`.padEnd(66) + '│');
  console.log(`│ 줄 단위 탐지율          │ ${lineDetectionRate.toFixed(1)}% (${linesAllDetected.length}/${linesWithSecrets.length})`.padEnd(66) + '│');
  console.log('└─────────────────────────┴─────────────────────────────────┘\n');

  // 범주별 결과
  console.log('📂 범주별 결과');
  console.log('────────────────────────────────────────────────────────────────────────────');
  console.log('범주                  총줄  비밀줄  줄탐지  항목탐지  오탐');
  console.log('────────────────────────────────────────────────────────────────────────────');

  const sortedCategories = Object.keys(categoryStats).sort();
  for (const cat of sortedCategories) {
    const stats = categoryStats[cat];
    const lineDetectionRate = stats.withSecrets > 0
      ? (stats.detected / stats.withSecrets * 100).toFixed(0) + '%'
      : '-';
    const itemDetectionRate = stats.totalItems > 0
      ? (stats.detectedItems / stats.totalItems * 100).toFixed(0) + '%'
      : '-';
    const catFPCount = stats.falsePositives;

    console.log(
      `${cat.padEnd(20)} ${String(stats.total).padStart(4)}  ${String(stats.withSecrets).padStart(6)}  ${lineDetectionRate.padStart(6)}  ${itemDetectionRate.padStart(8)}  ${String(catFPCount).padStart(4)}`
    );
  }
  console.log('');

  // 놓친 항목 (False Negatives)
  const missedItems = itemResults.filter(r => !r.allDetected);
  if (missedItems.length > 0) {
    console.log('❌ 놓친 항목 (False Negatives)');
    console.log('───────────────────────────────────────────────────────────────');
    for (const item of missedItems) {
      console.log(`[${item.case.category}]`);
      console.log(`  명령어: ${truncate(item.case.command, 70)}`);
      const missed = item.expandedSecrets.filter((_, i) => !item.detected[i]);
      console.log(`  놓친 비밀: ${missed.map(s => truncate(s, 30)).join(', ')}`);
      console.log('');
    }
  } else {
    console.log('✅ 모든 비밀 항목이 탐지됨\n');
  }

  // 오탐 목록 (False Positives)
  if (linesFalsePositive.length > 0) {
    console.log('⚠️  오탐 목록 (False Positives)');
    console.log('───────────────────────────────────────────────────────────────');
    for (const line of linesFalsePositive) {
      console.log(`[${line.case.category}]`);
      console.log(`  원본: ${truncate(line.case.command, 70)}`);
      console.log(`  결과: ${truncate(line.maskedCommand, 70)}`);
      console.log('');
    }
  } else {
    console.log('✅ 오탐 없음\n');
  }

  console.log('═══════════════════════════════════════════════════════════════');

  // 종료 코드: 탐지율 100%가 아니거나 오탐이 있으면 1
  if (detectionRate < 100 || falsePositiveRate > 0) {
    process.exit(1);
  }
}

function truncate(str: string, maxLen: number): string {
  if (str.length <= maxLen) return str;
  return str.slice(0, maxLen - 3) + '...';
}

runEvaluation();
