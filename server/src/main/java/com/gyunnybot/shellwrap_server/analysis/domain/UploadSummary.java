package com.gyunnybot.shellwrap_server.analysis.domain;

import java.util.Map;

/**
 * 업로드 요약 정보 (CLI가 계산해서 보내는 값).
 */
public record UploadSummary(
        int totalLines,
        int skippedLines,
        int timedLines,
        int maskedItems,
        Map<String, Integer> maskedByRule
) {
}
