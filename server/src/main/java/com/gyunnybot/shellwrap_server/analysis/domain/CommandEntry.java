package com.gyunnybot.shellwrap_server.analysis.domain;

/**
 * 정규화된 명령어 한 줄.
 *
 * @param normalized 정규화된 명령어 (예: "git commit -m <ARG>")
 * @param timestamp  실행 시각 (Unix timestamp, 없으면 null)
 */
public record CommandEntry(
        String normalized,
        Long timestamp
) {
}
