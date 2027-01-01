package com.gyunnybot.shellwrap_server.analysis.stats.card;

import java.util.List;

/**
 * 카드 2: 나의 TOP 5.
 * "1위는 {name}, {count}번 입력했어요"
 *
 * @param items TOP 5 명령어 목록 (1~5개)
 */
public record Top5Card(
        List<Item> items
) {
    /**
     * TOP 5 항목.
     *
     * @param name  명령어 이름
     * @param count 기록에 남은 횟수
     * @param ratio 전체 명령어 수 중 비율 (0-100)
     */
    public record Item(
            String name,
            int count,
            int ratio
    ) {
    }
}
