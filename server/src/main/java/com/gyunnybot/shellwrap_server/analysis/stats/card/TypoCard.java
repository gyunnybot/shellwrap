package com.gyunnybot.shellwrap_server.analysis.stats.card;

/**
 * 카드 4: 오타 대상.
 * "`{typo}`를 {typoCount}번 입력했어요. 아마 `{intended}`를 치려던 거겠죠?"
 *
 * @param typo          오타로 판단한 명령어 이름
 * @param intended      원래 치려던 것으로 보이는 명령어 이름
 * @param typoCount     오타가 기록에 남은 횟수
 * @param intendedCount 원래 명령어가 기록에 남은 횟수
 */
public record TypoCard(
        String typo,
        String intended,
        int typoCount,
        int intendedCount
) {
}
