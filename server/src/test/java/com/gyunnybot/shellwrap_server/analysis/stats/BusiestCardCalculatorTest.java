package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.card.BusiestCard;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BusiestCardCalculatorTest {

    private final BusiestCardCalculator calculator = new BusiestCardCalculator();
    private final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final ZoneId UTC = ZoneId.of("UTC");

    @Test
    void calculate_validTimestamps_returnsBusiestCard() {
        List<CommandEntry> commands = createCommandsWithTimestamps(60); // 60 commands

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNotNull();
        assertThat(result.weekday()).isBetween(1, 7);
        assertThat(result.hour()).isBetween(0, 23);
        assertThat(result.heatmap().length).isEqualTo(7);
        assertThat(result.heatmap()[0].length).isEqualTo(24);
    }

    @Test
    void calculate_lessThan50ValidTimestamps_returnsNull() {
        List<CommandEntry> commands = createCommandsWithTimestamps(40); // less than 50

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNull();
    }

    @Test
    void calculate_exactly49Lines_returnsNull() {
        // 49줄 경계: null 반환
        List<CommandEntry> commands = createCommandsWithTimestamps(49);

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNull();
    }

    @Test
    void calculate_exactly50Lines_returnsCard() {
        // 50줄 경계: 카드 반환
        List<CommandEntry> commands = createCommandsWithTimestamps(50);

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNotNull();
        assertThat(result.timedLines()).isEqualTo(50);
    }

    @Test
    void calculate_noTimestamps_returnsNull() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("npm install", null)
        );

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNull();
    }

    @Test
    void calculate_sameTimeslot_countsProperly() {
        // All commands at the same time
        long timestamp = 1735095600L; // 2024-12-25 12:00:00 KST

        List<CommandEntry> commands = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            commands.add(new CommandEntry("git status", timestamp));
        }

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNotNull();
        assertThat(result.hour()).isEqualTo(12);
        // 2024-12-25 is Wednesday (3)
        assertThat(result.weekday()).isEqualTo(3);
    }

    @Test
    void calculate_heatmapHasCorrectDimensions() {
        List<CommandEntry> commands = createCommandsWithTimestamps(60);

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNotNull();
        // 7 days x 24 hours
        assertThat(result.heatmap().length).isEqualTo(7);
        for (int[] hours : result.heatmap()) {
            assertThat(hours.length).isEqualTo(24);
        }
    }

    @Test
    void countValidTimestamps_returnsCorrectCount() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", 1735099200L),  // valid
                new CommandEntry("npm install", null),         // no timestamp
                new CommandEntry("cd <PATH>", 1735099200L)    // valid
        );

        int count = calculator.countValidTimestamps(commands);

        assertThat(count).isEqualTo(2);
    }

    @Test
    void calculate_sameTimestampDifferentTimezone_differentWeekdayHour() {
        // UTC 2024-12-22 (일요일) 16:00 = 서울 2024-12-23 (월요일) 01:00
        // 2024-12-22 16:00:00 UTC = 1734883200
        long timestamp = 1734883200L;

        List<CommandEntry> commands = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            commands.add(new CommandEntry("git status", timestamp));
        }

        BusiestCard resultUtc = calculator.calculate(commands, UTC);
        BusiestCard resultSeoul = calculator.calculate(commands, SEOUL);

        // UTC: 일요일(7) 16시
        assertThat(resultUtc.weekday()).isEqualTo(7);
        assertThat(resultUtc.hour()).isEqualTo(16);

        // 서울: 월요일(1) 01시 (UTC+9)
        assertThat(resultSeoul.weekday()).isEqualTo(1);
        assertThat(resultSeoul.hour()).isEqualTo(1);
    }

    @Test
    void calculate_tieBreaking_prefersLaterTime() {
        // 동점일 때 더 늦은 시간 선택
        // 월요일 10시와 월요일 20시에 각각 25회씩
        // 2024-12-23 (월요일) 10:00 KST = 2024-12-23 01:00 UTC = 1734915600
        // 2024-12-23 (월요일) 20:00 KST = 2024-12-23 11:00 UTC = 1734951600
        long morning = 1734915600L;
        long evening = 1734951600L;

        List<CommandEntry> commands = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            commands.add(new CommandEntry("git status", morning));
        }
        for (int i = 0; i < 25; i++) {
            commands.add(new CommandEntry("npm install", evening));
        }

        BusiestCard result = calculator.calculate(commands, SEOUL);

        // 동점이면 더 늦은 시간(20시) 선택
        assertThat(result.weekday()).isEqualTo(1); // 월요일
        assertThat(result.hour()).isEqualTo(20);
    }

    @Test
    void calculate_tieBreaking_prefersLaterWeekday() {
        // 동점일 때 더 늦은 요일 선택
        // 월요일 10시와 금요일 10시에 각각 25회씩
        // 2024-12-23 (월요일) 10:00 KST = 1734915600
        // 2024-12-27 (금요일) 10:00 KST = 1735261200
        long monday = 1734915600L;
        long friday = 1735261200L;

        List<CommandEntry> commands = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            commands.add(new CommandEntry("git status", monday));
        }
        for (int i = 0; i < 25; i++) {
            commands.add(new CommandEntry("npm install", friday));
        }

        BusiestCard result = calculator.calculate(commands, SEOUL);

        // 동점이면 더 늦은 요일(금요일=5) 선택
        assertThat(result.weekday()).isEqualTo(5);
        assertThat(result.hour()).isEqualTo(10);
    }

    @Test
    void calculate_heatmapSumEqualsTimedLines() {
        // 7×24 크기와 합계가 timedLines와 같은지
        List<CommandEntry> commands = createCommandsWithTimestamps(75);

        BusiestCard result = calculator.calculate(commands, SEOUL);

        assertThat(result).isNotNull();
        assertThat(result.timedLines()).isEqualTo(75);

        // 히트맵 합계 계산
        int heatmapSum = 0;
        for (int[] row : result.heatmap()) {
            for (int cell : row) {
                heatmapSum += cell;
            }
        }
        assertThat(heatmapSum).isEqualTo(result.timedLines());

        // 7×24 크기 확인
        assertThat(result.heatmap().length).isEqualTo(7);
        for (int[] row : result.heatmap()) {
            assertThat(row.length).isEqualTo(24);
        }
    }

    private List<CommandEntry> createCommandsWithTimestamps(int count) {
        List<CommandEntry> commands = new ArrayList<>();
        long baseTimestamp = 1735095600L; // 2024-12-25 12:00:00 KST

        for (int i = 0; i < count; i++) {
            // Spread across different times
            long timestamp = baseTimestamp + (i * 3600); // hourly intervals
            commands.add(new CommandEntry("git status", timestamp));
        }

        return commands;
    }
}
