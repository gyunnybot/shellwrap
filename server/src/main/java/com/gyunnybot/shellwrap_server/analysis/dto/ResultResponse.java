package com.gyunnybot.shellwrap_server.analysis.dto;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;

import java.time.Instant;
import java.util.Map;

/**
 * 분석 결과 응답 DTO.
 */
public record ResultResponse(
        String id,
        Instant createdAt,
        Instant expiresAt,
        String shell,
        String timezone,
        Map<String, Object> cards
) {
    public static ResultResponse from(Analysis analysis) {
        return new ResultResponse(
                analysis.getId(),
                analysis.getCreatedAt(),
                analysis.getExpiresAt(),
                analysis.getShell(),
                analysis.getTimezone(),
                analysis.getResultData() != null ? analysis.getResultData().cards() : null
        );
    }
}
