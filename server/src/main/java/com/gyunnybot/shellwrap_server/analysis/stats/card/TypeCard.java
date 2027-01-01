package com.gyunnybot.shellwrap_server.analysis.stats.card;

import java.util.Map;

/**
 * 카드 7: 개발자 유형.
 * "당신은 {typeName}! 개발 도구 명령어 중 {ratio}%가 {category} 관련이에요"
 *
 * @param typeName           유형 이름 (예: "Git 장인형")
 * @param category           가장 비중이 큰 분류 (예: "버전 관리")
 * @param ratio              해당 분류가 분류된 명령어 중 차지하는 비율 (0-100)
 * @param categoryShares     분류별 비율 (기타 제외)
 * @param uncategorizedRatio 기타(분류되지 않은) 명령어의 전체 대비 비율 (0-100)
 */
public record TypeCard(
        String typeName,
        String category,
        int ratio,
        Map<String, Integer> categoryShares,
        int uncategorizedRatio
) {
}
