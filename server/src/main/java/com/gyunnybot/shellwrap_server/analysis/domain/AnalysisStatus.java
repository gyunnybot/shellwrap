package com.gyunnybot.shellwrap_server.analysis.domain;

/**
 * 분석 작업의 내부 상태.
 * API 응답에서는 PROCESSING을 PENDING으로 보여준다.
 */
public enum AnalysisStatus {
    PENDING,
    PROCESSING,
    COMPLETED,
    FAILED
}
