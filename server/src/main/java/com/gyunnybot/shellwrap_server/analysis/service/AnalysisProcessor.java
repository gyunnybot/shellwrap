package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;

/**
 * 분석 로직 인터페이스.
 * 5~6일차에 실제 통계 계산 구현으로 교체할 예정.
 */
public interface AnalysisProcessor {

    /**
     * 업로드된 데이터를 분석하여 결과를 생성한다.
     *
     * @param analysis 분석할 Analysis 엔티티 (uploadData 포함)
     * @return 분석 결과 (cards 객체)
     * @throws AnalysisException 분석 중 오류 발생 시
     */
    ResultData process(Analysis analysis) throws AnalysisException;
}
