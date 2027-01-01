package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;

/**
 * 테스트용 항상 실패하는 분석기.
 */
public class FailingAnalysisProcessor implements AnalysisProcessor {

    @Override
    public ResultData process(Analysis analysis) throws AnalysisException {
        throw new AnalysisException("분석 중 오류가 발생했습니다");
    }
}
