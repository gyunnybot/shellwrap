package com.gyunnybot.shellwrap_server.analysis.domain;

/**
 * 단축키 카드 후보 (CLI가 계산해서 보내는 값).
 *
 * @param command        정규화된 명령어 (예: "docker compose -f <PATH> up -d")
 * @param count          등장 횟수
 * @param length         원래 명령어 글자 수
 * @param suggestedAlias 추천 단축키 이름 (예: "dcup")
 */
public record AliasCandidate(
        String command,
        int count,
        int length,
        String suggestedAlias
) {
}
