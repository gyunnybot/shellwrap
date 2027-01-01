package com.gyunnybot.shellwrap_server.analysis.exception;

/**
 * 기록이 100줄 미만일 때 발생하는 예외.
 * 422 Unprocessable Entity로 응답한다.
 */
public class InsufficientDataException extends RuntimeException {

    private final int totalLines;

    public InsufficientDataException(int totalLines) {
        super("기록이 너무 적습니다: " + totalLines + "줄 (최소 100줄 필요)");
        this.totalLines = totalLines;
    }

    public int getTotalLines() {
        return totalLines;
    }
}
