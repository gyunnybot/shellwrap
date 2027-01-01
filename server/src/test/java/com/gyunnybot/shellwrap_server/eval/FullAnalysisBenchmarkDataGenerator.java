package com.gyunnybot.shellwrap_server.eval;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 전체 분석 벤치마크용 현실적인 데이터 생성기.
 *
 * <h3>생성 기준 (현실적인 개발자 히스토리 기반)</h3>
 * <ul>
 *   <li>명령어 종류: 약 80종 (git, docker, npm 등 주요 도구)</li>
 *   <li>시간 기록 비율: 95% (대부분 zsh 사용 가정)</li>
 *   <li>파이프 비율: 약 15% (grep, awk 등)</li>
 *   <li>반복 묶음 비율: 약 25% (git add→commit→push 등)</li>
 *   <li>제외 명령(ls, cd 등) 비율: 약 20%</li>
 * </ul>
 */
public class FullAnalysisBenchmarkDataGenerator {

    private static final long SEED = 42L;
    private static final long BASE_TIMESTAMP = 1704067200L; // 2024-01-01 00:00:00 UTC

    // 주요 명령어 (약 80종)
    private static final String[] MAIN_COMMANDS = {
        // Git (가장 많이 사용)
        "git status", "git add <PATH>", "git commit -m <ARG>", "git push origin <ARG>",
        "git pull origin <ARG>", "git checkout <ARG>", "git branch", "git log --oneline",
        "git diff", "git stash", "git stash pop", "git merge <ARG>", "git rebase <ARG>",

        // npm/yarn
        "npm install", "npm run build", "npm run dev", "npm run test", "npm start",
        "yarn install", "yarn build", "yarn dev",

        // Docker
        "docker ps", "docker images", "docker compose up -d", "docker compose down",
        "docker compose logs -f <ARG>", "docker build -t <ARG> <PATH>",
        "docker run -d -p<ARG> <ARG>", "docker stop <ARG>", "docker rm <ARG>",

        // kubectl
        "kubectl get pods", "kubectl get pods -n <ARG>", "kubectl describe pod <ARG>",
        "kubectl logs <ARG>", "kubectl logs -f <ARG>", "kubectl apply -f <PATH>",
        "kubectl delete -f <PATH>", "kubectl exec -it <ARG> -- <ARG>",

        // 빌드 도구
        "./gradlew build", "./gradlew test", "./gradlew bootRun", "./gradlew clean",
        "mvn clean install", "mvn test", "make", "make clean", "make test",

        // Python
        "python <PATH>", "python3 <PATH>", "pip install <ARG>", "pytest",
        "pip freeze", "python -m venv <ARG>",

        // 파일 조작
        "vim <PATH>", "code <PATH>", "cat <PATH>", "less <PATH>",
        "mkdir -p <PATH>", "rm -rf <PATH>", "cp <PATH> <PATH>", "mv <PATH> <PATH>",
        "touch <PATH>", "chmod <ARG> <PATH>",

        // 검색/조회
        "grep <ARG> <PATH>", "find <PATH> -name <ARG>", "ag <ARG>",
        "curl -X GET <ARG>", "curl -X POST -d <ARG> <ARG>", "wget <ARG>",

        // SSH/원격
        "ssh <ARG>", "scp <PATH> <ARG>", "rsync -avz <PATH> <ARG>",

        // 시스템
        "ps aux", "top", "htop", "df -h", "du -sh <PATH>", "free -m",
        "tail -f <PATH>", "head -n <ARG> <PATH>",

        // AWS
        "aws s3 ls", "aws s3 cp <PATH> <ARG>", "aws ec2 describe-instances",

        // 기타
        "node <PATH>", "java -jar <PATH>", "go run <PATH>", "cargo build", "cargo test"
    };

    // 제외 명령어 (높은 빈도)
    private static final String[] EXCLUDED_COMMANDS = {
        "ls", "ls -la", "ls -l", "cd <PATH>", "cd ..", "pwd", "clear", "echo <ARG>"
    };

    // 파이프 명령어
    private static final String[] PIPE_COMMANDS = {
        "cat <PATH> | grep <ARG>",
        "ps aux | grep <ARG>",
        "docker ps | grep <ARG>",
        "git log --oneline | head -n <ARG>",
        "kubectl get pods | grep <ARG>",
        "ls -la | wc -l",
        "cat <PATH> | awk <ARG>",
        "find <PATH> -name <ARG> | xargs grep <ARG>"
    };

    // 반복 패턴
    private static final String[][] REPEAT_PATTERNS = {
        {"git add <PATH>", "git commit -m <ARG>", "git push origin <ARG>"},
        {"git status", "git diff", "git add <PATH>"},
        {"npm run build", "npm run test"},
        {"docker compose down", "docker compose up -d"},
        {"kubectl get pods", "kubectl describe pod <ARG>", "kubectl logs <ARG>"},
        {"./gradlew clean", "./gradlew build", "./gradlew test"},
        {"git pull origin <ARG>", "git merge <ARG>"}
    };

    private final Random random;
    private long currentTimestamp;

    public FullAnalysisBenchmarkDataGenerator() {
        this.random = new Random(SEED);
        this.currentTimestamp = BASE_TIMESTAMP;
    }

    /**
     * 지정된 줄 수만큼 현실적인 명령어 데이터를 생성한다.
     */
    public List<CommandEntry> generate(int targetLines) {
        List<CommandEntry> commands = new ArrayList<>(targetLines);

        while (commands.size() < targetLines) {
            double roll = random.nextDouble();

            if (roll < 0.25 && commands.size() + 3 <= targetLines) {
                // 25%: 반복 패턴 삽입
                String[] pattern = REPEAT_PATTERNS[random.nextInt(REPEAT_PATTERNS.length)];
                for (String cmd : pattern) {
                    commands.add(createEntry(cmd));
                    // 패턴 사이에 잡음 삽입 (30% 확률)
                    if (random.nextDouble() < 0.3 && commands.size() < targetLines) {
                        commands.add(createEntry(randomExcluded()));
                    }
                }
            } else if (roll < 0.40) {
                // 15%: 파이프 명령어
                commands.add(createEntry(randomPipe()));
            } else if (roll < 0.60) {
                // 20%: 제외 명령어 (ls, cd 등)
                commands.add(createEntry(randomExcluded()));
            } else {
                // 40%: 일반 명령어
                commands.add(createEntry(randomMain()));
            }

            // 5%는 타임스탬프 없음
            if (random.nextDouble() < 0.05) {
                CommandEntry last = commands.get(commands.size() - 1);
                commands.set(commands.size() - 1,
                    new CommandEntry(last.normalized(), null));
            }
        }

        return commands.subList(0, targetLines);
    }

    private CommandEntry createEntry(String normalized) {
        // 시간 간격: 5초~5분 (평균 30초)
        int gapSeconds = 5 + random.nextInt(295);

        // 10% 확률로 30분 이상 (세션 분리)
        if (random.nextDouble() < 0.10) {
            gapSeconds = 1800 + random.nextInt(3600);
        }

        currentTimestamp += gapSeconds;
        return new CommandEntry(normalized, currentTimestamp);
    }

    private String randomMain() {
        return MAIN_COMMANDS[random.nextInt(MAIN_COMMANDS.length)];
    }

    private String randomExcluded() {
        return EXCLUDED_COMMANDS[random.nextInt(EXCLUDED_COMMANDS.length)];
    }

    private String randomPipe() {
        return PIPE_COMMANDS[random.nextInt(PIPE_COMMANDS.length)];
    }

    /**
     * 생성된 데이터의 통계를 출력한다.
     */
    public static void printStats(List<CommandEntry> commands) {
        int withTimestamp = 0;
        int pipeCount = 0;
        java.util.Set<String> distinctCommands = new java.util.HashSet<>();

        for (CommandEntry cmd : commands) {
            if (cmd.timestamp() != null) withTimestamp++;
            if (cmd.normalized().contains("|")) pipeCount++;

            String name = cmd.normalized().split("\\s+")[0];
            distinctCommands.add(name);
        }

        System.out.printf("  총 줄 수: %,d%n", commands.size());
        System.out.printf("  시간 기록 비율: %.1f%%%n", 100.0 * withTimestamp / commands.size());
        System.out.printf("  파이프 비율: %.1f%%%n", 100.0 * pipeCount / commands.size());
        System.out.printf("  명령어 종류: %d%n", distinctCommands.size());
    }
}
