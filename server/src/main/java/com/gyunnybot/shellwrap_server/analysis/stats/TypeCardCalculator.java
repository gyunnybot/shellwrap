package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.stats.card.TypeCard;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 카드 7: 개발자 유형 계산기.
 */
public class TypeCardCalculator {

    /**
     * 카드 표시 최소 조건: 분류된 명령어가 전체의 20% 이상
     */
    private static final int MIN_CATEGORIZED_RATIO = 20;

    /**
     * 유형 결정 최소 비율: 가장 큰 분류가 30% 이상이어야 유형 부여
     */
    private static final int MIN_TYPE_RATIO = 30;

    /**
     * 분류표: 명령어 → 분류
     */
    private static final Map<String, String> COMMAND_CATEGORIES = Map.ofEntries(
            // 버전 관리
            Map.entry("git", "버전 관리"),
            Map.entry("gh", "버전 관리"),

            // 컨테이너·인프라
            Map.entry("docker", "컨테이너·인프라"),
            Map.entry("kubectl", "컨테이너·인프라"),
            Map.entry("terraform", "컨테이너·인프라"),
            Map.entry("aws", "컨테이너·인프라"),
            Map.entry("podman", "컨테이너·인프라"),
            Map.entry("helm", "컨테이너·인프라"),
            Map.entry("minikube", "컨테이너·인프라"),

            // JavaScript
            Map.entry("npm", "JavaScript"),
            Map.entry("yarn", "JavaScript"),
            Map.entry("pnpm", "JavaScript"),
            Map.entry("node", "JavaScript"),
            Map.entry("npx", "JavaScript"),
            Map.entry("bun", "JavaScript"),
            Map.entry("deno", "JavaScript"),

            // Python
            Map.entry("python", "Python"),
            Map.entry("python3", "Python"),
            Map.entry("pip", "Python"),
            Map.entry("pip3", "Python"),
            Map.entry("poetry", "Python"),
            Map.entry("pipenv", "Python"),
            Map.entry("conda", "Python"),

            // Java
            Map.entry("java", "Java"),
            Map.entry("gradle", "Java"),
            Map.entry("./gradlew", "Java"),
            Map.entry("mvn", "Java"),
            Map.entry("./mvnw", "Java"),

            // 원격 접속
            Map.entry("ssh", "원격 접속"),
            Map.entry("scp", "원격 접속"),
            Map.entry("rsync", "원격 접속"),
            Map.entry("sftp", "원격 접속"),

            // 편집기
            Map.entry("vim", "편집기"),
            Map.entry("nvim", "편집기"),
            Map.entry("nano", "편집기"),
            Map.entry("code", "편집기"),
            Map.entry("emacs", "편집기")
    );

    /**
     * 분류 → 유형 이름
     */
    private static final Map<String, String> TYPE_NAMES = Map.of(
            "버전 관리", "Git 장인형",
            "컨테이너·인프라", "인프라 지휘관형",
            "JavaScript", "패키지 수집가형",
            "Python", "파이썬 탐험가형",
            "Java", "빌드 장인형",
            "원격 접속", "서버 순례자형",
            "편집기", "에디터 거주자형"
    );

    /**
     * 개발자 유형 카드를 계산한다.
     *
     * @param commandCounts 명령어별 횟수
     * @return TypeCard, 조건 미충족 시 null
     */
    public TypeCard calculate(Map<String, Integer> commandCounts) {
        if (commandCounts.isEmpty()) {
            return null;
        }

        // 분류별 횟수 집계
        Map<String, Integer> categoryCounts = new HashMap<>();
        int totalCommands = 0;
        int categorizedCommands = 0;

        for (Map.Entry<String, Integer> entry : commandCounts.entrySet()) {
            String cmd = entry.getKey();
            int count = entry.getValue();
            totalCommands += count;

            String category = COMMAND_CATEGORIES.get(cmd);
            if (category != null) {
                categoryCounts.merge(category, count, Integer::sum);
                categorizedCommands += count;
            }
        }

        // 최소 조건: 분류된 명령어가 전체의 20% 이상
        int uncategorizedRatio = totalCommands > 0
                ? Math.round((totalCommands - categorizedCommands) * 100.0f / totalCommands)
                : 100;

        if (categorizedCommands * 100 < totalCommands * MIN_CATEGORIZED_RATIO) {
            return null;
        }

        // 분류별 비율 계산 (분류된 명령어 중 비율)
        Map<String, Integer> categoryShares = new LinkedHashMap<>();
        final int finalCategorizedCommands = categorizedCommands;

        // 횟수 내림차순 정렬하여 비율 계산
        categoryCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(entry -> {
                    int ratio = Math.round(entry.getValue() * 100.0f / finalCategorizedCommands);
                    if (ratio > 0) {
                        categoryShares.put(entry.getKey(), ratio);
                    }
                });

        // 가장 큰 분류 찾기
        String topCategory = null;
        int topRatio = 0;
        for (Map.Entry<String, Integer> entry : categoryShares.entrySet()) {
            if (entry.getValue() > topRatio) {
                topRatio = entry.getValue();
                topCategory = entry.getKey();
            }
        }

        // 유형 이름 결정
        String typeName;
        String category;
        int ratio;

        if (topRatio >= MIN_TYPE_RATIO && topCategory != null) {
            // 30% 이상이면 해당 유형
            typeName = TYPE_NAMES.getOrDefault(topCategory, topCategory + "형");
            category = topCategory;
            ratio = topRatio;
        } else {
            // 30% 미만이면 올라운더형
            typeName = "올라운더형";
            category = topCategory != null ? topCategory : "기타";
            ratio = topRatio;
        }

        return new TypeCard(typeName, category, ratio, categoryShares, uncategorizedRatio);
    }
}
