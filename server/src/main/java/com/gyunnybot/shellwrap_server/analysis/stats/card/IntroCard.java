package com.gyunnybot.shellwrap_server.analysis.stats.card;

/**
 * 카드 1: 인트로.
 * "기록에 남은 명령어 {totalLines}줄을 분석했어요"
 *
 * @param totalLines       분석한 명령어 줄 수
 * @param distinctCommands 서로 다른 명령어 이름 수
 * @param firstDate        첫 기록 날짜 (yyyy-MM-dd, 없으면 null)
 * @param lastDate         마지막 기록 날짜 (yyyy-MM-dd, 없으면 null)
 * @param activeDays       명령어를 입력한 날의 수 (없으면 null)
 */
public record IntroCard(
        int totalLines,
        int distinctCommands,
        String firstDate,
        String lastDate,
        Integer activeDays
) {
}
