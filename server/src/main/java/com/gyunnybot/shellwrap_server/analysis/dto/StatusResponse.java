package com.gyunnybot.shellwrap_server.analysis.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 분석 상태 조회 응답.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record StatusResponse(
        String id,
        String status,
        String url,    // completed일 때만
        String error   // failed일 때만
) {
    public static StatusResponse pending(String id) {
        return new StatusResponse(id, "pending", null, null);
    }

    public static StatusResponse completed(String id, String url) {
        return new StatusResponse(id, "completed", url, null);
    }

    public static StatusResponse failed(String id, String error) {
        return new StatusResponse(id, "failed", null, error);
    }
}
