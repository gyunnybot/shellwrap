package com.gyunnybot.shellwrap_server.analysis.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;

import java.time.Instant;
import java.util.Map;

/**
 * 분석 결과 응답 DTO.
 * api-spec.md의 GET /api/result/:id 응답 형식을 따른다.
 *
 * <ul>
 *   <li>pending: id, status, createdAt</li>
 *   <li>failed: id, status, error, createdAt</li>
 *   <li>completed: id, status, createdAt, expiresAt, shell, timezone, cards</li>
 * </ul>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ResultResponse(
        String id,
        String status,
        Instant createdAt,
        String error,           // failed일 때만
        Instant expiresAt,      // completed일 때만
        String shell,           // completed일 때만
        String timezone,        // completed일 때만
        Map<String, Object> cards  // completed일 때만
) {
    /**
     * pending/processing 상태 응답
     */
    public static ResultResponse pending(Analysis analysis) {
        return new ResultResponse(
                analysis.getId(),
                "pending",
                analysis.getCreatedAt(),
                null,
                null,
                null,
                null,
                null
        );
    }

    /**
     * failed 상태 응답
     */
    public static ResultResponse failed(Analysis analysis) {
        return new ResultResponse(
                analysis.getId(),
                "failed",
                analysis.getCreatedAt(),
                analysis.getErrorMessage(),
                null,
                null,
                null,
                null
        );
    }

    /**
     * completed 상태 응답
     */
    public static ResultResponse completed(Analysis analysis) {
        return new ResultResponse(
                analysis.getId(),
                "completed",
                analysis.getCreatedAt(),
                null,
                analysis.getExpiresAt(),
                analysis.getShell(),
                analysis.getTimezone(),
                analysis.getResultData() != null ? analysis.getResultData().cards() : null
        );
    }

    /**
     * Analysis 상태에 따라 적절한 응답 생성
     */
    public static ResultResponse from(Analysis analysis) {
        return switch (analysis.getStatus()) {
            case COMPLETED -> completed(analysis);
            case FAILED -> failed(analysis);
            default -> pending(analysis);  // PENDING, PROCESSING
        };
    }
}
