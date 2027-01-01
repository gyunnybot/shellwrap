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
