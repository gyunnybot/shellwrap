package com.gyunnybot.shellwrap_server.eval;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.*;
import com.gyunnybot.shellwrap_server.analysis.stats.card.*;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.lang.management.MemoryUsage;
import java.time.ZoneId;
import java.util.*;

/**
 * 전체 카드 분석 성능 벤치마크.
 *
 * <h3>측정 항목</h3>
 * <ul>
 *   <li>줄 수별 분석 시간 (1만, 5만, 10만)</li>
 *   <li>카드별 시간 (어느 카드가 느린지)</li>
 *   <li>메모리 사용량 (분석 중 최대 힙)</li>
 * </ul>
 *
 * <h3>실행 방법</h3>
 * <pre>
 * ./gradlew benchmarkFullAnalysis
 * ./gradlew benchmarkFullAnalysis -Xmx512m  # 메모리 제한 테스트
 * </pre>
 */
public class FullAnalysisBenchmark {

    private static final int WARMUP_RUNS = 3;
    private static final int MEASUREMENT_RUNS = 5;
    private static final String TIMEZONE = "Asia/Seoul";

    // 계산기 인스턴스
    private final IntroCardCalculator introCalculator = new IntroCardCalculator();
    private final Top5CardCalculator top5Calculator = new Top5CardCalculator();
    private final BusiestCardCalculator busiestCalculator = new BusiestCardCalculator();
    private final TypoCardCalculator typoCalculator = new TypoCardCalculator();
    private final TypeCardCalculator typeCalculator = new TypeCardCalculator();
    private final SequenceCardCalculator sequenceCalculator = new SequenceCardCalculator();

    public static void main(String[] args) {
        var benchmark = new FullAnalysisBenchmark();
        benchmark.run();
    }

    public void run() {
        printSystemInfo();

        System.out.println("\n=== 전체 카드 분석 벤치마크 ===\n");

        // 데이터 생성
        System.out.println("데이터 생성 중...");
        var generator = new FullAnalysisBenchmarkDataGenerator();
        List<CommandEntry> data100k = generator.generate(100_000);
        List<CommandEntry> data50k = data100k.subList(0, 50_000);
        List<CommandEntry> data10k = data100k.subList(0, 10_000);

        System.out.println("\n[데이터 통계]");
        FullAnalysisBenchmarkDataGenerator.printStats(data100k);

        // 워밍업
        System.out.println("\n워밍업 중 (" + WARMUP_RUNS + "회)...");
        for (int i = 0; i < WARMUP_RUNS; i++) {
            runFullAnalysis(data10k);
            System.gc(); // 워밍업 후 GC
        }

        // 측정
        System.out.println("\n[측정 결과]");
        System.out.println("─".repeat(70));
        System.out.printf("%-10s │ %10s │ %10s │ %12s │ %12s%n",
            "줄 수", "중앙값(ms)", "최댓값(ms)", "처리속도", "메모리(MB)");
        System.out.println("─".repeat(70));

        measureAndPrint("10,000", data10k);
        measureAndPrint("50,000", data50k);
        measureAndPrint("100,000", data100k);

        System.out.println("─".repeat(70));

        // 카드별 시간 (10만 줄 기준)
        System.out.println("\n[카드별 분석 시간 (10만 줄)]");
        measureByCard(data100k);

        // 메모리 제한 테스트
        System.out.println("\n[메모리 제한 테스트]");
        testMemoryLimit(data100k);
    }

    private void printSystemInfo() {
        System.out.println("=== 시스템 정보 ===");
        System.out.printf("JDK: %s (%s)%n",
            System.getProperty("java.version"),
            System.getProperty("java.vendor"));
        System.out.printf("OS: %s %s (%s)%n",
            System.getProperty("os.name"),
            System.getProperty("os.version"),
            System.getProperty("os.arch"));

        var runtime = Runtime.getRuntime();
        System.out.printf("CPU 코어: %d%n", runtime.availableProcessors());
        System.out.printf("최대 힙: %,d MB%n", runtime.maxMemory() / 1024 / 1024);
    }

    private void measureAndPrint(String label, List<CommandEntry> data) {
        // GC 후 측정 시작
        System.gc();
        try { Thread.sleep(100); } catch (InterruptedException ignored) {}

        List<Long> times = new ArrayList<>();
        long maxMemory = 0;

        for (int i = 0; i < MEASUREMENT_RUNS; i++) {
            System.gc();

            long beforeMem = getUsedMemory();
            long start = System.nanoTime();
            runFullAnalysis(data);
            long elapsed = System.nanoTime() - start;
            long afterMem = getUsedMemory();

            times.add(elapsed);
            maxMemory = Math.max(maxMemory, afterMem - beforeMem);
        }

        // 정렬해서 중앙값, 최댓값 계산
        Collections.sort(times);
        long median = times.get(MEASUREMENT_RUNS / 2);
        long max = times.get(MEASUREMENT_RUNS - 1);

        double medianMs = median / 1_000_000.0;
        double maxMs = max / 1_000_000.0;
        long linesPerSec = (long) (data.size() / (medianMs / 1000));
        double memoryMb = maxMemory / 1024.0 / 1024.0;

        System.out.printf("%-10s │ %10.1f │ %10.1f │ %,10d/s │ %10.1f%n",
            label, medianMs, maxMs, linesPerSec, memoryMb);
    }

    private void measureByCard(List<CommandEntry> data) {
        ZoneId zoneId = ZoneId.of(TIMEZONE);
        int totalLines = data.size();

        // 공통 데이터 준비
        Map<String, Integer> commandCounts = top5Calculator.getCommandCounts(data);
        List<String> notInstalled = List.of("gti", "dokcer", "nmp", "gitp", "pythno");

        System.out.println("─".repeat(40));
        System.out.printf("%-20s │ %10s%n", "카드", "시간(ms)");
        System.out.println("─".repeat(40));

        // Intro
        long start = System.nanoTime();
        IntroCard intro = introCalculator.calculate(data, totalLines, zoneId);
        long introTime = System.nanoTime() - start;
        System.out.printf("%-20s │ %10.2f%n", "1. Intro", introTime / 1_000_000.0);

        // Top5
        start = System.nanoTime();
        Top5Card top5 = top5Calculator.calculate(data);
        long top5Time = System.nanoTime() - start;
        System.out.printf("%-20s │ %10.2f%n", "2. Top5", top5Time / 1_000_000.0);

        // Busiest
        start = System.nanoTime();
        BusiestCard busiest = busiestCalculator.calculate(data, zoneId);
        long busiestTime = System.nanoTime() - start;
        System.out.printf("%-20s │ %10.2f%n", "3. Busiest", busiestTime / 1_000_000.0);

        // Typo
        start = System.nanoTime();
        TypoCard typo = typoCalculator.calculate(commandCounts, notInstalled);
        long typoTime = System.nanoTime() - start;
        System.out.printf("%-20s │ %10.2f%n", "4. Typo", typoTime / 1_000_000.0);

        // Sequence
        start = System.nanoTime();
        List<SequenceCard> sequences = sequenceCalculator.calculate(data, TIMEZONE);
        long sequenceTime = System.nanoTime() - start;
        System.out.printf("%-20s │ %10.2f%n", "5. Sequence", sequenceTime / 1_000_000.0);

        // Type
        start = System.nanoTime();
        TypeCard type = typeCalculator.calculate(commandCounts);
        long typeTime = System.nanoTime() - start;
        System.out.printf("%-20s │ %10.2f%n", "7. Type", typeTime / 1_000_000.0);

        System.out.println("─".repeat(40));

        double totalTime = (introTime + top5Time + busiestTime + typoTime + sequenceTime + typeTime) / 1_000_000.0;
        System.out.printf("%-20s │ %10.2f%n", "합계", totalTime);
        System.out.println("─".repeat(40));

        // 비율 계산
        System.out.println("\n[카드별 비율]");
        double[] times = {introTime, top5Time, busiestTime, typoTime, sequenceTime, typeTime};
        String[] names = {"Intro", "Top5", "Busiest", "Typo", "Sequence", "Type"};
        double total = Arrays.stream(times).sum();

        for (int i = 0; i < times.length; i++) {
            double pct = 100.0 * times[i] / total;
            int bars = (int) (pct / 2);
            System.out.printf("%-10s %5.1f%% %s%n", names[i], pct, "█".repeat(bars));
        }
    }

    private void testMemoryLimit(List<CommandEntry> data) {
        Runtime runtime = Runtime.getRuntime();
        long maxHeap = runtime.maxMemory();

        System.out.printf("현재 최대 힙: %,d MB%n", maxHeap / 1024 / 1024);

        // 강제 GC 후 측정
        System.gc();
        try { Thread.sleep(200); } catch (InterruptedException ignored) {}

        long beforeUsed = getUsedMemory();
        runFullAnalysis(data);
        long afterUsed = getUsedMemory();

        long usedDelta = afterUsed - beforeUsed;
        System.out.printf("분석 중 메모리 증가: %,d MB%n", usedDelta / 1024 / 1024);

        if (maxHeap <= 512 * 1024 * 1024) {
            System.out.println("✓ 512MB 힙에서 10만 줄 분석 성공");
        } else {
            System.out.println("(참고: -Xmx512m으로 다시 실행하여 메모리 제한 테스트)");
        }
    }

    private void runFullAnalysis(List<CommandEntry> commands) {
        ZoneId zoneId = ZoneId.of(TIMEZONE);
        int totalLines = commands.size();

        // 공통 데이터
        Map<String, Integer> commandCounts = top5Calculator.getCommandCounts(commands);
        List<String> notInstalled = List.of("gti", "dokcer", "nmp");

        // 각 카드 계산
        introCalculator.calculate(commands, totalLines, zoneId);
        top5Calculator.calculate(commands);
        busiestCalculator.calculate(commands, zoneId);
        typoCalculator.calculate(commandCounts, notInstalled);
        sequenceCalculator.calculate(commands, TIMEZONE);
        typeCalculator.calculate(commandCounts);
    }

    private long getUsedMemory() {
        MemoryMXBean memBean = ManagementFactory.getMemoryMXBean();
        MemoryUsage heapUsage = memBean.getHeapMemoryUsage();
        return heapUsage.getUsed();
    }
}
