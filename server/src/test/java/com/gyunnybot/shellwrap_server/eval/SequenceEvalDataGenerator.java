package com.gyunnybot.shellwrap_server.eval;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.io.File;
import java.io.IOException;
import java.util.*;

/**
 * 반복 작업 찾기 평가 데이터 생성기.
 * 난수 시드를 고정하여 항상 같은 데이터를 생성한다.
 */
public class SequenceEvalDataGenerator {

    private static final long SEED = 42L;
    private static final String OUTPUT_DIR = "src/test/resources/sequence-eval";

    // 제외 명령 (잡음으로 사용)
    private static final List<String> EXCLUDED_COMMANDS = List.of(
            "ls", "ls -la", "ls -l",
            "cd <PATH>", "cd ..", "cd",
            "clear", "pwd",
            "echo <ARG>", "cat <PATH>"
    );

    // 무관한 명령 (잡음으로 사용)
    private static final List<String> NOISE_COMMANDS = List.of(
            "grep <ARG> <PATH>", "find <PATH> -name <ARG>",
            "curl <ARG>", "wget <ARG>",
            "vim <PATH>", "code <PATH>",
            "tail -f <PATH>", "head <PATH>",
            "ps aux", "top", "htop",
            "df -h", "du -sh <PATH>",
            "chmod <ARG> <PATH>", "chown <ARG> <PATH>",
            "cp <PATH> <PATH>", "mv <PATH> <PATH>", "rm <PATH>",
            "mkdir -p <PATH>", "touch <PATH>",
            "man <ARG>", "which <ARG>", "whoami"
    );

    private final Random random;
    private final ObjectMapper mapper;

    public SequenceEvalDataGenerator() {
        this.random = new Random(SEED);
        this.mapper = JsonMapper.builder()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .build();
    }

    public static void main(String[] args) throws IOException {
        var generator = new SequenceEvalDataGenerator();
        generator.generateAll();
        System.out.println("평가 데이터 생성 완료: " + OUTPUT_DIR);
    }

    public void generateAll() throws IOException {
        var scenarios = new ArrayList<Map<String, Object>>();

        scenarios.add(generateScenario01());
        scenarios.add(generateScenario02());
        scenarios.add(generateScenario03());
        scenarios.add(generateScenario04());
        scenarios.add(generateScenario05());
        scenarios.add(generateScenario06());
        scenarios.add(generateScenario07());
        scenarios.add(generateScenario08());
        scenarios.add(generateScenario09());
        scenarios.add(generateScenario10());

        // scenarios.json 저장
        var scenariosFile = Map.of("scenarios", scenarios);
        mapper.writeValue(new File(OUTPUT_DIR + "/scenarios.json"), scenariosFile);
    }

    /**
     * 시나리오 01: git 기본 흐름
     * add → commit → push가 잡음 사이에 10회 반복
     */
    private Map<String, Object> generateScenario01() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L; // 2024-01-01 00:00:00 UTC

        List<String> pattern = List.of(
                "git add <PATH>",
                "git commit -m <ARG>",
                "git push origin <ARG>"
        );

        for (int i = 0; i < 10; i++) {
            // 잡음 2~5개
            int noiseCount = 2 + random.nextInt(4);
            for (int j = 0; j < noiseCount; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10 + random.nextInt(60);
            }

            // 패턴 삽입
            for (String cmd : pattern) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 5 + random.nextInt(30);
            }
        }

        // 마지막 잡음
        for (int j = 0; j < 3; j++) {
            commands.add(makeCommand(randomNoise(), timestamp));
            timestamp += 10;
        }

        saveData("scenario-01", commands);

        return Map.of(
                "id", "scenario-01",
                "name", "git 기본 흐름",
                "description", "add → commit → push가 잡음 사이에 10회 반복",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("git add", "git commit", "git push"),
                                "minCount", 8,
                                "maxCount", 12
                        )
                )
        );
    }

    /**
     * 시나리오 02: 배포 흐름 (4단계)
     * ./gradlew build → docker build → docker push → ssh
     */
    private Map<String, Object> generateScenario02() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        List<String> pattern = List.of(
                "./gradlew build",
                "docker build -t <ARG> <PATH>",
                "docker push <ARG>",
                "ssh <ARG>"
        );

        for (int i = 0; i < 8; i++) {
            // 잡음
            int noiseCount = 3 + random.nextInt(5);
            for (int j = 0; j < noiseCount; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 30 + random.nextInt(120);
            }

            // 패턴
            for (String cmd : pattern) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 60 + random.nextInt(300); // 배포는 시간이 걸림
            }
        }

        saveData("scenario-02", commands);

        return Map.of(
                "id", "scenario-02",
                "name", "배포 흐름",
                "description", "build → docker build → push → ssh (4단계) 8회 반복",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("./gradlew build", "docker build", "docker push", "ssh"),
                                "minCount", 6,
                                "maxCount", 10
                        )
                )
        );
    }

    /**
     * 시나리오 03: 옵션만 다름
     * kubectl get pods -n namespace가 옵션만 달라도 같은 묶음으로 잡혀야 함
     */
    private Map<String, Object> generateScenario03() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        List<List<String>> patternVariants = List.of(
                List.of("kubectl get pods -n <ARG>", "kubectl describe pod <ARG>", "kubectl logs <ARG>"),
                List.of("kubectl get pods -o wide", "kubectl describe pod <ARG>", "kubectl logs -f <ARG>"),
                List.of("kubectl get pods --all-namespaces", "kubectl describe pod <ARG>", "kubectl logs --tail <ARG> <ARG>")
        );

        for (int i = 0; i < 12; i++) {
            // 잡음
            for (int j = 0; j < 2 + random.nextInt(3); j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10 + random.nextInt(30);
            }

            // 패턴 (변형 중 하나 선택)
            List<String> variant = patternVariants.get(random.nextInt(patternVariants.size()));
            for (String cmd : variant) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 5 + random.nextInt(20);
            }
        }

        saveData("scenario-03", commands);

        return Map.of(
                "id", "scenario-03",
                "name", "옵션만 다름",
                "description", "kubectl get → describe → logs가 옵션만 달라도 같은 묶음",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("kubectl get pods", "kubectl describe pod", "kubectl logs"),
                                "minCount", 10,
                                "maxCount", 14
                        )
                )
        );
    }

    /**
     * 시나리오 04: 세션 끊김 (30분 간격)
     * 두 세션에서 각각 다른 패턴 반복
     */
    private Map<String, Object> generateScenario04() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        // 세션 1: npm 작업 흐름
        List<String> pattern1 = List.of("npm install", "npm run build", "npm test");
        for (int i = 0; i < 6; i++) {
            for (int j = 0; j < 2; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10;
            }
            for (String cmd : pattern1) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 30 + random.nextInt(60);
            }
        }

        // 30분 이상 간격
        timestamp += 2400; // 40분

        // 세션 2: python 작업 흐름
        List<String> pattern2 = List.of("pip install <ARG>", "python <PATH>", "pytest");
        for (int i = 0; i < 5; i++) {
            for (int j = 0; j < 2; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10;
            }
            for (String cmd : pattern2) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 20 + random.nextInt(40);
            }
        }

        saveData("scenario-04", commands);

        return Map.of(
                "id", "scenario-04",
                "name", "세션 끊김",
                "description", "30분 간격으로 세션 분리, 각 세션에서 다른 패턴",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("npm install", "npm run build", "npm test"),
                                "minCount", 5,
                                "maxCount", 7
                        ),
                        Map.of(
                                "commands", List.of("pip install", "python", "pytest"),
                                "minCount", 4,
                                "maxCount", 6
                        )
                )
        );
    }

    /**
     * 시나리오 05: 시간 없음
     * 타임스탬프 없이 순서만으로 패턴 찾기
     */
    private Map<String, Object> generateScenario05() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();

        List<String> pattern = List.of("git status", "git diff", "git add <PATH>");

        for (int i = 0; i < 15; i++) {
            // 잡음
            for (int j = 0; j < 1 + random.nextInt(3); j++) {
                commands.add(makeCommandNoTime(randomNoise()));
            }

            // 패턴
            for (String cmd : pattern) {
                commands.add(makeCommandNoTime(cmd));
            }
        }

        saveData("scenario-05", commands);

        return Map.of(
                "id", "scenario-05",
                "name", "시간 없음",
                "description", "타임스탬프 없이 git status → diff → add 15회 반복",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("git status", "git diff", "git add"),
                                "minCount", 13,
                                "maxCount", 17
                        )
                )
        );
    }

    /**
     * 시나리오 06: 반복 없음
     * 정답이 없어야 함
     */
    private Map<String, Object> generateScenario06() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        // 무작위 명령만
        List<String> allCommands = new ArrayList<>();
        allCommands.addAll(EXCLUDED_COMMANDS);
        allCommands.addAll(NOISE_COMMANDS);
        allCommands.addAll(List.of(
                "git status", "git log", "git branch",
                "docker ps", "docker images",
                "npm list", "npm outdated"
        ));

        for (int i = 0; i < 150; i++) {
            String cmd = allCommands.get(random.nextInt(allCommands.size()));
            commands.add(makeCommand(cmd, timestamp));
            timestamp += 10 + random.nextInt(60);
        }

        saveData("scenario-06", commands);

        return Map.of(
                "id", "scenario-06",
                "name", "반복 없음",
                "description", "무작위 명령만, 반복 패턴 없음",
                "expectedSequences", List.of()
        );
    }

    /**
     * 시나리오 07: 단일 명령 반복
     * 같은 명령만 연달아 반복 (묶음으로 잡지 않아야 함)
     */
    private Map<String, Object> generateScenario07() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        // git status만 20번
        for (int i = 0; i < 20; i++) {
            commands.add(makeCommand("git status", timestamp));
            timestamp += 5 + random.nextInt(10);
        }

        // 잡음
        for (int i = 0; i < 10; i++) {
            commands.add(makeCommand(randomNoise(), timestamp));
            timestamp += 10;
        }

        // npm test만 15번
        for (int i = 0; i < 15; i++) {
            commands.add(makeCommand("npm test", timestamp));
            timestamp += 10 + random.nextInt(20);
        }

        // 잡음
        for (int i = 0; i < 10; i++) {
            commands.add(makeCommand(randomNoise(), timestamp));
            timestamp += 10;
        }

        // docker ps만 10번
        for (int i = 0; i < 10; i++) {
            commands.add(makeCommand("docker ps", timestamp));
            timestamp += 5;
        }

        saveData("scenario-07", commands);

        return Map.of(
                "id", "scenario-07",
                "name", "단일 명령 반복",
                "description", "같은 명령만 연달아 반복 (묶음 아님)",
                "expectedSequences", List.of()
        );
    }

    /**
     * 시나리오 08: 회전 테스트
     * 같은 흐름이 다른 시작점에서 반복 (회전 합침 확인)
     */
    private Map<String, Object> generateScenario08() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        // A → B → C 패턴
        List<String> patternA = List.of("git add <PATH>", "git commit -m <ARG>", "git push origin <ARG>");
        // B → C → A 회전
        List<String> patternB = List.of("git commit -m <ARG>", "git push origin <ARG>", "git add <PATH>");
        // C → A → B 회전
        List<String> patternC = List.of("git push origin <ARG>", "git add <PATH>", "git commit -m <ARG>");

        // 각 회전을 여러 번
        for (int round = 0; round < 3; round++) {
            // A 회전 4번
            for (int i = 0; i < 4; i++) {
                for (int j = 0; j < 2; j++) {
                    commands.add(makeCommand(randomNoise(), timestamp));
                    timestamp += 10;
                }
                for (String cmd : patternA) {
                    commands.add(makeCommand(cmd, timestamp));
                    timestamp += 10;
                }
            }

            // B 회전 3번
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 2; j++) {
                    commands.add(makeCommand(randomNoise(), timestamp));
                    timestamp += 10;
                }
                for (String cmd : patternB) {
                    commands.add(makeCommand(cmd, timestamp));
                    timestamp += 10;
                }
            }

            // C 회전 3번
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 2; j++) {
                    commands.add(makeCommand(randomNoise(), timestamp));
                    timestamp += 10;
                }
                for (String cmd : patternC) {
                    commands.add(makeCommand(cmd, timestamp));
                    timestamp += 10;
                }
            }
        }

        saveData("scenario-08", commands);

        // 세 회전 합쳐서 30번, 가장 많은 회전(A)이 12번
        return Map.of(
                "id", "scenario-08",
                "name", "회전 테스트",
                "description", "같은 흐름의 3가지 회전이 섞여서 반복 (합쳐서 최댓값)",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("git add", "git commit", "git push"),
                                "minCount", 10,
                                "maxCount", 14
                        )
                )
        );
    }

    /**
     * 시나리오 09: 부분집합
     * 긴 묶음(A→B→C→D)과 짧은 묶음(A→B→C)이 함께
     * 짧은 묶음은 제거되어야 함
     */
    private Map<String, Object> generateScenario09() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        List<String> longPattern = List.of(
                "npm install",
                "npm run lint",
                "npm run build",
                "npm run deploy"
        );

        List<String> shortPattern = List.of(
                "npm install",
                "npm run lint",
                "npm run build"
        );

        // 긴 패턴 10번
        for (int i = 0; i < 10; i++) {
            for (int j = 0; j < 2; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10;
            }
            for (String cmd : longPattern) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 30;
            }
        }

        // 짧은 패턴만 2번 (긴 패턴 안의 짧은 패턴과 합치면 12번)
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10;
            }
            for (String cmd : shortPattern) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 30;
            }
        }

        saveData("scenario-09", commands);

        // 긴 패턴 10번, 짧은 패턴 12번 → 10 >= 12 * 0.8 (9.6) → 짧은 것 제거
        return Map.of(
                "id", "scenario-09",
                "name", "부분집합",
                "description", "긴 묶음(4단계) 10번, 짧은 묶음(3단계)은 부분집합으로 제거",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("npm install", "npm run lint", "npm run build", "npm run deploy"),
                                "minCount", 8,
                                "maxCount", 12
                        )
                )
        );
    }

    /**
     * 시나리오 10: 복합
     * 여러 독립적인 패턴이 섞임
     */
    private Map<String, Object> generateScenario10() throws IOException {
        var commands = new ArrayList<Map<String, Object>>();
        long timestamp = 1704067200L;

        List<String> pattern1 = List.of("git pull", "git merge <ARG>");
        List<String> pattern2 = List.of("docker compose up -d", "docker compose logs -f <ARG>");

        // 두 패턴을 번갈아 반복
        for (int i = 0; i < 8; i++) {
            // 패턴 1
            for (int j = 0; j < 2; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10;
            }
            for (String cmd : pattern1) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 20;
            }

            // 패턴 2
            for (int j = 0; j < 2; j++) {
                commands.add(makeCommand(randomNoise(), timestamp));
                timestamp += 10;
            }
            for (String cmd : pattern2) {
                commands.add(makeCommand(cmd, timestamp));
                timestamp += 30;
            }
        }

        saveData("scenario-10", commands);

        return Map.of(
                "id", "scenario-10",
                "name", "복합",
                "description", "git pull→merge와 docker compose up→logs 두 패턴이 섞임",
                "expectedSequences", List.of(
                        Map.of(
                                "commands", List.of("git pull", "git merge"),
                                "minCount", 6,
                                "maxCount", 10
                        ),
                        Map.of(
                                "commands", List.of("docker compose up", "docker compose logs"),
                                "minCount", 6,
                                "maxCount", 10
                        )
                )
        );
    }

    private Map<String, Object> makeCommand(String normalized, long timestamp) {
        return Map.of("normalized", normalized, "timestamp", timestamp);
    }

    private Map<String, Object> makeCommandNoTime(String normalized) {
        return Map.of("normalized", normalized);
    }

    private String randomNoise() {
        if (random.nextBoolean()) {
            return EXCLUDED_COMMANDS.get(random.nextInt(EXCLUDED_COMMANDS.size()));
        } else {
            return NOISE_COMMANDS.get(random.nextInt(NOISE_COMMANDS.size()));
        }
    }

    private void saveData(String scenarioId, List<Map<String, Object>> commands) throws IOException {
        var data = Map.of(
                "shell", "zsh",
                "timezone", "Asia/Seoul",
                "commands", commands
        );
        mapper.writeValue(new File(OUTPUT_DIR + "/data/" + scenarioId + ".json"), data);
    }
}
