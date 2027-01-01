package com.gyunnybot.shellwrap_server.analysis.exception;

/**
 * 삭제 토큰이 없거나 틀렸을 때 발생하는 예외.
 */
public class InvalidDeleteTokenException extends RuntimeException {

    public InvalidDeleteTokenException() {
        super("삭제 권한이 없습니다");
    }
}
