package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.card.BusiestCard;
import com.gyunnybot.shellwrap_server.analysis.stats.util.TimestampValidator;

import java.time.ZoneId;
import java.util.List;

/**
 * 카드 3: 가장 바빴던 시간 계산기.
 */
public class BusiestCardCalculator {

    /**
     * 카드 표시 최소 조건: 유효한 타임스탬프가 50개 이상
     */
    private static final int MIN_TIMED_LINES = 50;

    /**
     * 가장 바빴던 시간 카드를 계산한다.
     *
     * @param commands 명령어 목록
     * @param zoneId   사용자 시간대
     * @return BusiestCard, 조건 미충족 시 null
     */
    public BusiestCard calculate(List<CommandEntry> commands, ZoneId zoneId) {
        // 7×24 히트맵 (요일별 시간대별 명령어 수)
        int[][] heatmap = new int[7][24];
        int validTimestamps = 0;

        for (CommandEntry entry : commands) {
            if (TimestampValidator.isValid(entry.timestamp())) {
                int weekday = TimestampValidator.getWeekday(entry.timestamp(), zoneId);
                int hour = TimestampValidator.getHour(entry.timestamp(), zoneId);

                if (weekday >= 1 && weekday <= 7 && hour >= 0 && hour <= 23) {
                    heatmap[weekday - 1][hour]++;
                    validTimestamps++;
                }
            }
        }

        // 최소 조건 확인
        if (validTimestamps < MIN_TIMED_LINES) {
            return null;
        }

        // 가장 많은 칸 찾기 (동점이면 더 늦은 시간 선택)
        int maxCount = 0;
        int busiestWeekday = 1;
        int busiestHour = 0;

        for (int w = 0; w < 7; w++) {
            for (int h = 0; h < 24; h++) {
                if (heatmap[w][h] > maxCount ||
                        (heatmap[w][h] == maxCount && shouldPrefer(w, h, busiestWeekday - 1, busiestHour))) {
                    maxCount = heatmap[w][h];
                    busiestWeekday = w + 1;
                    busiestHour = h;
                }
            }
        }

        return new BusiestCard(busiestWeekday, busiestHour, heatmap, validTimestamps);
    }

    /**
     * 동점일 때 더 늦은 시간을 선호한다.
     * 같은 요일이면 더 늦은 시간, 다른 요일이면 더 늦은 요일을 선호.
     */
    private boolean shouldPrefer(int w1, int h1, int w2, int h2) {
        if (w1 != w2) {
            return w1 > w2;
        }
        return h1 > h2;
    }

    /**
     * 유효한 타임스탬프 수를 반환한다 (timedLines).
     */
    public int countValidTimestamps(List<CommandEntry> commands) {
        int count = 0;
        for (CommandEntry entry : commands) {
            if (TimestampValidator.isValid(entry.timestamp())) {
                count++;
            }
        }
        return count;
    }
}
