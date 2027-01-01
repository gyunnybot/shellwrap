package com.gyunnybot.shellwrap_server.analysis.dto;

/**
 * 업로드 API 응답.
 */
public record UploadResponse(
        String id,
        String url,
        String status,
        String deleteToken
) {
}
