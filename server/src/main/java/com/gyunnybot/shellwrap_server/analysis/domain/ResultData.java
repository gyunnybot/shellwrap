package com.gyunnybot.shellwrap_server.analysis.domain;

import java.util.Map;

/**
 * 분석 결과 (JSON 컬럼에 저장).
 * 5~6일차에 카드별 구조를 정의할 예정.
 * 지금은 cards를 Map으로 두어 유연하게 저장한다.
 */
public record ResultData(
        Map<String, Object> cards
) {
    public static ResultData empty() {
        return new ResultData(Map.of());
    }
}
