package com.gyunnybot.shellwrap_server.analysis.service;

/**
 * 분석 중 발생하는 예외.
 * 사용자에게 보여줄 메시지만 포함하고, 내부 예외나 민감 정보는 포함하지 않는다.
 */
public class AnalysisException extends RuntimeException {

    private final String userMessage;

    public AnalysisException(String userMessage) {
        super(userMessage);
        this.userMessage = userMessage;
    }

    public AnalysisException(String userMessage, Throwable cause) {
        super(userMessage, cause);
        this.userMessage = userMessage;
    }

    /**
     * 사용자에게 보여줄 짧은 오류 메시지.
     */
    public String getUserMessage() {
        return userMessage;
    }
}
