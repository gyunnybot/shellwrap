package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.card.Top5Card;
import com.gyunnybot.shellwrap_server.analysis.stats.util.CommandSplitter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 카드 2: TOP 5 계산기.
 */
public class Top5CardCalculator {

    /**
     * TOP 5 카드를 계산한다.
     *
     * @param commands 명령어 목록
     * @return Top5Card
     */
    public Top5Card calculate(List<CommandEntry> commands) {
        // 명령어 이름별 횟수 집계
        Map<String, Integer> counts = new HashMap<>();
        int totalCommands = 0;

        for (CommandEntry entry : commands) {
            List<String> splitCommands = CommandSplitter.split(entry.normalized());
            for (String cmd : splitCommands) {
                String name = CommandSplitter.extractCommandName(cmd);
                if (name != null && !CommandSplitter.shouldExclude(name)) {
                    counts.merge(name, 1, Integer::sum);
                    totalCommands++;
                }
            }
        }

        if (totalCommands == 0) {
            return new Top5Card(List.of());
        }

        // 횟수 내림차순, 같으면 이름 알파벳순으로 정렬
        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(counts.entrySet());
        sorted.sort(Comparator
                .comparingInt((Map.Entry<String, Integer> e) -> e.getValue()).reversed()
                .thenComparing(Map.Entry::getKey));

        // TOP 5 (또는 그 미만) 추출
        List<Top5Card.Item> items = new ArrayList<>();
        int limit = Math.min(5, sorted.size());
        int finalTotalCommands = totalCommands;

        for (int i = 0; i < limit; i++) {
            Map.Entry<String, Integer> e = sorted.get(i);
            int ratio = Math.round(e.getValue() * 100.0f / finalTotalCommands);
            items.add(new Top5Card.Item(e.getKey(), e.getValue(), ratio));
        }

        return new Top5Card(items);
    }

    /**
     * 명령어 이름별 횟수를 반환한다 (오타 계산에 재사용).
     */
    public Map<String, Integer> getCommandCounts(List<CommandEntry> commands) {
        Map<String, Integer> counts = new HashMap<>();
        for (CommandEntry entry : commands) {
            List<String> splitCommands = CommandSplitter.split(entry.normalized());
            for (String cmd : splitCommands) {
                String name = CommandSplitter.extractCommandName(cmd);
                if (name != null && !CommandSplitter.shouldExclude(name)) {
                    counts.merge(name, 1, Integer::sum);
                }
            }
        }
        return counts;
    }
}
