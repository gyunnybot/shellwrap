package com.gyunnybot.shellwrap_server.eval;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * 반복 작업 찾기 평가 실행기.
 * 구현이 완료되면 SequenceCardCalculator를 호출하여 결과를 비교한다.
 */
public class SequenceEvalRunner {

    private static final String DATA_DIR = "src/test/resources/sequence-eval";
    private final ObjectMapper mapper = JsonMapper.builder().build();

    public static void main(String[] args) throws IOException {
        var runner = new SequenceEvalRunner();
        runner.run();
    }

    public void run() throws IOException {
        System.out.println("=== 반복 작업 찾기 평가 ===\n");

        var scenariosFile = new File(DATA_DIR + "/scenarios.json");
        if (!scenariosFile.exists()) {
            System.out.println("평가 데이터가 없습니다. 먼저 SequenceEvalDataGenerator를 실행하세요.");
            return;
        }

        JsonNode root = mapper.readTree(scenariosFile);
        JsonNode scenarios = root.get("scenarios");

        int totalExpected = 0;
        int totalFound = 0;
        int totalWrong = 0;
        int totalResults = 0;
        int totalAccurate = 0;
        int totalFoundForAccuracy = 0;

        for (JsonNode scenario : scenarios) {
            String id = scenario.get("id").asText();
            String name = scenario.get("name").asText();
            String description = scenario.get("description").asText();
            JsonNode expectedSequences = scenario.get("expectedSequences");

            System.out.printf("[%s] %s%n", id, name);
            System.out.printf("  설명: %s%n", description);

            // 정답 출력
            if (expectedSequences.isEmpty()) {
                System.out.println("  정답: (없음)");
            } else {
                for (JsonNode expected : expectedSequences) {
                    List<String> commands = new ArrayList<>();
                    for (JsonNode cmd : expected.get("commands")) {
                        commands.add(cmd.asText());
                    }
                    int min = expected.get("minCount").asInt();
                    int max = expected.get("maxCount").asInt();
                    System.out.printf("  정답: %s (%d~%d회)%n", commands, min, max);
                }
            }

            // 데이터 파일 로드
            var dataFile = new File(DATA_DIR + "/data/" + id + ".json");
            if (!dataFile.exists()) {
                System.out.println("  [오류] 데이터 파일 없음\n");
                continue;
            }

            // TODO: SequenceCardCalculator 호출
            // 지금은 빈 결과
            List<SequenceResult> results = calculateSequences(dataFile);

            // 결과 출력
            if (results.isEmpty()) {
                System.out.println("  결과: (없음)");
            } else {
                for (int i = 0; i < results.size(); i++) {
                    SequenceResult r = results.get(i);
                    String match = isMatch(r, expectedSequences) ? " ✓" : "";
                    System.out.printf("  결과 #%d: %s x %d%s%n", i + 1, r.commands, r.repeatCount, match);
                }
            }

            // 지표 계산
            int expectedCount = expectedSequences.size();
            int foundCount = countFound(results, expectedSequences);
            int wrongCount = results.size() - foundCount;
            int accurateCount = countAccurate(results, expectedSequences);

            if (expectedCount > 0) {
                totalExpected += expectedCount;
                totalFound += foundCount;
                totalFoundForAccuracy += foundCount;
                totalAccurate += accurateCount;
            }
            totalWrong += wrongCount;
            totalResults += results.size();

            // 시나리오별 지표
            if (expectedCount > 0) {
                System.out.printf("  찾음: %d/%d, 잘못: %d/%d, 횟수 정확: %d/%d%n",
                        foundCount, expectedCount, wrongCount, results.size(),
                        accurateCount, foundCount);
            } else {
                System.out.printf("  찾음: N/A, 잘못: %d/%d, 횟수 정확: N/A%n",
                        wrongCount, results.size());
            }
            System.out.println();
        }

        // 전체 지표
        System.out.println("--- 전체 ---");
        if (totalExpected > 0) {
            System.out.printf("찾아낸 비율: %.1f%% (%d/%d)%n",
                    100.0 * totalFound / totalExpected, totalFound, totalExpected);
        } else {
            System.out.println("찾아낸 비율: N/A (정답 없음)");
        }
        if (totalResults > 0) {
            System.out.printf("잘못 찾은 비율: %.1f%% (%d/%d)%n",
                    100.0 * totalWrong / totalResults, totalWrong, totalResults);
        } else {
            System.out.println("잘못 찾은 비율: 0.0% (0/0)");
        }
        if (totalFoundForAccuracy > 0) {
            System.out.printf("횟수 정확도: %.1f%% (%d/%d)%n",
                    100.0 * totalAccurate / totalFoundForAccuracy, totalAccurate, totalFoundForAccuracy);
        } else {
            System.out.println("횟수 정확도: N/A (찾은 것 없음)");
        }
    }

    /**
     * 시퀀스 계산 (TODO: 실제 구현 연결)
     */
    private List<SequenceResult> calculateSequences(File dataFile) throws IOException {
        // TODO: SequenceCardCalculator 구현 후 연결
        // JsonNode data = mapper.readTree(dataFile);
        // return sequenceCardCalculator.calculate(data);
        return List.of(); // 빈 결과
    }

    private boolean isMatch(SequenceResult result, JsonNode expectedSequences) {
        for (JsonNode expected : expectedSequences) {
            List<String> expectedCommands = new ArrayList<>();
            for (JsonNode cmd : expected.get("commands")) {
                expectedCommands.add(cmd.asText());
            }
            if (sequenceMatches(result.commands, expectedCommands)) {
                return true;
            }
        }
        return false;
    }

    private boolean sequenceMatches(List<String> actual, List<String> expected) {
        if (actual.size() != expected.size()) {
            return false;
        }
        // 회전 비교
        for (int rotation = 0; rotation < expected.size(); rotation++) {
            boolean match = true;
            for (int i = 0; i < expected.size(); i++) {
                String actualCmd = actual.get(i);
                String expectedCmd = expected.get((i + rotation) % expected.size());
                if (!actualCmd.equals(expectedCmd)) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
    }

    private int countFound(List<SequenceResult> results, JsonNode expectedSequences) {
        int count = 0;
        Set<Integer> matched = new HashSet<>();
        for (SequenceResult result : results) {
            for (int i = 0; i < expectedSequences.size(); i++) {
                if (matched.contains(i)) continue;
                JsonNode expected = expectedSequences.get(i);
                List<String> expectedCommands = new ArrayList<>();
                for (JsonNode cmd : expected.get("commands")) {
                    expectedCommands.add(cmd.asText());
                }
                if (sequenceMatches(result.commands, expectedCommands)) {
                    matched.add(i);
                    count++;
                    break;
                }
            }
        }
        return count;
    }

    private int countAccurate(List<SequenceResult> results, JsonNode expectedSequences) {
        int count = 0;
        for (SequenceResult result : results) {
            for (JsonNode expected : expectedSequences) {
                List<String> expectedCommands = new ArrayList<>();
                for (JsonNode cmd : expected.get("commands")) {
                    expectedCommands.add(cmd.asText());
                }
                if (sequenceMatches(result.commands, expectedCommands)) {
                    int min = expected.get("minCount").asInt();
                    int max = expected.get("maxCount").asInt();
                    if (result.repeatCount >= min && result.repeatCount <= max) {
                        count++;
                    }
                    break;
                }
            }
        }
        return count;
    }

    /**
     * 시퀀스 결과 (임시, 나중에 SequenceCard로 교체)
     */
    public record SequenceResult(List<String> commands, int repeatCount) {}
}
