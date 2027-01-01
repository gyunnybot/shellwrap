package com.gyunnybot.shellwrap_server.analysis.exception;

/**
 * timezone 값이 유효한 ZoneId가 아닐 때 발생하는 예외.
 * 400 Bad Request로 응답한다.
 */
public class InvalidTimezoneException extends RuntimeException {

    public InvalidTimezoneException(String timezone) {
        super("유효하지 않은 timezone입니다: " + timezone);
    }
}
