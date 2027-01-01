package com.gyunnybot.shellwrap_server.common.exception;

import com.gyunnybot.shellwrap_server.analysis.exception.AnalysisNotFoundException;
import com.gyunnybot.shellwrap_server.analysis.exception.InsufficientDataException;
import com.gyunnybot.shellwrap_server.analysis.exception.InvalidDeleteTokenException;
import com.gyunnybot.shellwrap_server.analysis.exception.InvalidTimezoneException;
import com.gyunnybot.shellwrap_server.analysis.exception.UnsupportedNormalizerVersionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

/**
 * 전역 예외 처리.
 * 응답과 로그에 요청 본문 내용을 포함하지 않는다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Validation 오류 (필수 필드 누락, 형식 오류 등).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> fieldErrors = new HashMap<>();

        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(error.getField(), error.getDefaultMessage());
        }

        Map<String, Object> body = new HashMap<>();
        body.put("error", "요청 검증 실패");
        body.put("fields", fieldErrors);

        // 필드 이름만 로그 (값은 로그하지 않음)
        log.warn("요청 검증 실패: {}", fieldErrors.keySet());

        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 분석 결과를 찾을 수 없음 (만료 포함).
     */
    @ExceptionHandler(AnalysisNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotFound(AnalysisNotFoundException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", "분석 결과를 찾을 수 없습니다");

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    /**
     * 삭제 권한 없음 (토큰 없거나 틀림).
     */
    @ExceptionHandler(InvalidDeleteTokenException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidToken(InvalidDeleteTokenException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());

        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(body);
    }

    /**
     * 지원하지 않는 normalizerVersion.
     */
    @ExceptionHandler(UnsupportedNormalizerVersionException.class)
    public ResponseEntity<Map<String, Object>> handleUnsupportedVersion(UnsupportedNormalizerVersionException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", "지원하지 않는 normalizerVersion입니다");
        body.put("fields", Map.of("normalizerVersion", "지원하는 버전: 1"));

        log.warn("지원하지 않는 normalizerVersion: {}", ex.getVersion());

        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 데이터 부족 (100줄 미만).
     * 422 Unprocessable Entity로 응답.
     */
    @ExceptionHandler(InsufficientDataException.class)
    public ResponseEntity<Map<String, Object>> handleInsufficientData(InsufficientDataException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", "insufficient_data");
        body.put("totalLines", ex.getTotalLines());

        log.warn("데이터 부족: {}줄", ex.getTotalLines());

        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(body);
    }

    /**
     * 유효하지 않은 timezone.
     */
    @ExceptionHandler(InvalidTimezoneException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidTimezone(InvalidTimezoneException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", "유효하지 않은 timezone입니다");
        body.put("fields", Map.of("timezone", ex.getMessage()));

        log.warn("유효하지 않은 timezone");

        return ResponseEntity.badRequest().body(body);
    }

    /**
     * JSON 파싱 오류.
     * 요청 본문 내용을 응답에 포함하지 않는다.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleJsonParseError(HttpMessageNotReadableException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", "잘못된 JSON 형식입니다");

        // 원본 예외 메시지에는 요청 내용이 포함될 수 있으므로 일반 메시지만 로그
        log.warn("JSON 파싱 오류 발생");

        return ResponseEntity.badRequest().body(body);
    }

    /**
     * 기타 예외.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGeneral(Exception ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", "서버 오류가 발생했습니다");

        // 스택 트레이스는 남기되, 요청 내용은 포함하지 않음
        log.error("처리되지 않은 예외", ex);

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(body);
    }
}
