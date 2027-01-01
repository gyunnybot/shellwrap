package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 빈 결과를 반환하는 임시 분석기.
 * 5~6일차에 실제 통계 계산 구현으로 교체할 예정.
 */
@Component
public class PlaceholderAnalysisProcessor implements AnalysisProcessor {

    @Override
    public ResultData process(Analysis analysis) {
        // 모든 카드를 null로 설정 (실제 계산은 5~6일차)
        Map<String, Object> cards = new HashMap<>();
        cards.put("intro", null);
        cards.put("top5", null);
        cards.put("busiest", null);
        cards.put("typo", null);
        cards.put("sequence", null);
        cards.put("alias", null);
        cards.put("type", null);

        return new ResultData(cards);
    }
}
