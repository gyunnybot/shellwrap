package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.stats.card.TypeCard;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.gyunnybot.shellwrap_server.analysis.stats.DeveloperTypeConstants.*;

/**
 * 카드 7: 개발자 유형 계산기.
 *
 * 비율 계산: 분류된 명령어만을 분모로 삼는다 (card.md).
 * 예: git 100회, npm 50회, 기타 200회 → git 비율 = 100/(100+50) = 67%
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
        if (totalCommands == 0 || categorizedCommands * 100 < totalCommands * MIN_CATEGORIZED_RATIO) {
            return null;
        }

        // 기타(분류되지 않은) 비율
        int uncategorizedRatio = Math.round((totalCommands - categorizedCommands) * 100.0f / totalCommands);

        // 분류별 비율 계산 (분류된 명령어 중 비율) - 횟수 내림차순 정렬
        Map<String, Integer> categoryShares = new LinkedHashMap<>();
        final int finalCategorizedCommands = categorizedCommands;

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
            if (topCategory == null || entry.getValue() > topRatio) {
                topRatio = entry.getValue();
                topCategory = entry.getKey();
            }
            // LinkedHashMap이므로 첫 번째가 가장 큰 것
            break;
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
            // 30% 미만이면 올라운더형, 상위 3개 분류 비율 보여줌
            typeName = TYPE_ALLROUNDER;
            category = topCategory != null ? topCategory : "기타";
            ratio = topRatio;
        }

        return new TypeCard(typeName, category, ratio, categoryShares, uncategorizedRatio);
    }
}
