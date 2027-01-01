package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.card.IntroCard;
import com.gyunnybot.shellwrap_server.analysis.stats.util.CommandSplitter;
import com.gyunnybot.shellwrap_server.analysis.stats.util.TimestampValidator;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 카드 1: 인트로 계산기.
 */
public class IntroCardCalculator {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;

    /**
     * 인트로 카드를 계산한다.
     *
     * @param commands   명령어 목록
     * @param totalLines 전체 줄 수 (summary.totalLines)
     * @param zoneId     사용자 시간대
     * @return IntroCard
     */
    public IntroCard calculate(List<CommandEntry> commands, int totalLines, ZoneId zoneId) {
        Set<String> distinctCommands = new HashSet<>();
        Set<LocalDate> activeDates = new HashSet<>();
        LocalDate firstDate = null;
        LocalDate lastDate = null;

        for (CommandEntry entry : commands) {
            // 명령어 분리 및 명령어 이름 추출
            List<String> splitCommands = CommandSplitter.split(entry.normalized());
            for (String cmd : splitCommands) {
                String name = CommandSplitter.extractCommandName(cmd);
                if (name != null && !CommandSplitter.shouldExclude(name)) {
                    distinctCommands.add(name);
                }
            }

            // 유효한 타임스탬프가 있으면 날짜 정보 수집
            if (TimestampValidator.isValid(entry.timestamp())) {
                LocalDate date = TimestampValidator.toLocalDate(entry.timestamp(), zoneId);
                if (date != null) {
                    activeDates.add(date);
                    if (firstDate == null || date.isBefore(firstDate)) {
                        firstDate = date;
                    }
                    if (lastDate == null || date.isAfter(lastDate)) {
                        lastDate = date;
                    }
                }
            }
        }

        // 날짜 정보가 있으면 포맷팅
        String firstDateStr = firstDate != null ? firstDate.format(DATE_FORMAT) : null;
        String lastDateStr = lastDate != null ? lastDate.format(DATE_FORMAT) : null;
        Integer activeDays = !activeDates.isEmpty() ? activeDates.size() : null;

        return new IntroCard(
                totalLines,
                distinctCommands.size(),
                firstDateStr,
                lastDateStr,
                activeDays
        );
    }
}
