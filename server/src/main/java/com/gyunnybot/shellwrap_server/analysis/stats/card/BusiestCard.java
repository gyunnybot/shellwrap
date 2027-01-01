package com.gyunnybot.shellwrap_server.analysis.stats.card;

/**
 * 카드 3: 가장 바빴던 시간.
 * "{weekday}요일 {hour}시에 명령어를 가장 많이 입력했어요"
 *
 * @param weekday    가장 바빴던 요일 (1=월요일, 7=일요일)
 * @param hour       가장 바빴던 시간 (0-23)
 * @param heatmap    요일×시간 히트맵 (7×24 배열)
 * @param timedLines 유효한 타임스탬프가 있는 줄 수
 */
public record BusiestCard(
        int weekday,
        int hour,
        int[][] heatmap,
        int timedLines
) {
}
