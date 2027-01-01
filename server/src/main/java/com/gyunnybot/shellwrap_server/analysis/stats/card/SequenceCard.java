package com.gyunnybot.shellwrap_server.analysis.stats.card;

import java.util.List;

/**
 * 카드 5: 반복의 아이콘.
 * "`{commands}` 묶음을 {repeatCount}번 반복했어요"
 *
 * @param commands    묶음을 이루는 정규화된 명령어 목록 (2~5개)
 * @param repeatCount 묶음이 연달아 나타난 횟수
 */
public record SequenceCard(
        List<String> commands,
        int repeatCount
) {
}
