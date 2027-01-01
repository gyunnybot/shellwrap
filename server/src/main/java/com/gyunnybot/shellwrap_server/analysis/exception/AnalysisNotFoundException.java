package com.gyunnybot.shellwrap_server.analysis.exception;

public class AnalysisNotFoundException extends RuntimeException {

    private final String id;

    public AnalysisNotFoundException(String id) {
        super("분석 결과를 찾을 수 없습니다: " + id);
        this.id = id;
    }

    public String getId() {
        return id;
    }
}
