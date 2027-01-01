package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.card.IntroCard;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IntroCardCalculatorTest {

    private final IntroCardCalculator calculator = new IntroCardCalculator();
    private final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Test
    void calculate_withTimestamps_returnsAllFields() {
        // 2024-12-23 00:00 KST = 2024-12-22 15:00 UTC = 1734879600
        // 2024-12-24 00:00 KST = 2024-12-23 15:00 UTC = 1734966000
        // 2024-12-25 00:00 KST = 2024-12-24 15:00 UTC = 1735052400
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", 1734879600L),      // 2024-12-23 KST
                new CommandEntry("git commit -m <ARG>", 1734966000L),  // 2024-12-24 KST
                new CommandEntry("npm install", 1735052400L)      // 2024-12-25 KST
        );

        IntroCard result = calculator.calculate(commands, 100, SEOUL);

        assertThat(result.totalLines()).isEqualTo(100);
        assertThat(result.distinctCommands()).isEqualTo(2); // git, npm
        assertThat(result.firstDate()).isEqualTo("2024-12-23");
        assertThat(result.lastDate()).isEqualTo("2024-12-25");
        assertThat(result.activeDays()).isEqualTo(3);
    }

    @Test
    void calculate_withoutTimestamps_returnsNullDates() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("npm install", null)
        );

        IntroCard result = calculator.calculate(commands, 50, SEOUL);

        assertThat(result.totalLines()).isEqualTo(50);
        assertThat(result.firstDate()).isNull();
        assertThat(result.lastDate()).isNull();
        assertThat(result.activeDays()).isNull();
    }

    @Test
    void calculate_mixedTimestamps_countsOnlyValid() {
        // 2024-12-25 00:00 KST = 1735052400
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", 1735052400L),  // valid
                new CommandEntry("npm install", null),         // no timestamp
                new CommandEntry("cd <PATH>", 1735052400L)    // valid, same day
        );

        IntroCard result = calculator.calculate(commands, 100, SEOUL);

        assertThat(result.activeDays()).isEqualTo(1); // same day
        assertThat(result.firstDate()).isEqualTo("2024-12-25");
        assertThat(result.lastDate()).isEqualTo("2024-12-25");
    }

    @Test
    void calculate_excludesPlaceholders_fromDistinctCount() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("<PATH>", null),   // placeholder, excluded
                new CommandEntry("<ARG>", null)     // placeholder, excluded
        );

        IntroCard result = calculator.calculate(commands, 100, SEOUL);

        // Only "git" should be counted
        assertThat(result.distinctCommands()).isEqualTo(1);
    }

    @Test
    void calculate_pipelineCommands_countsEachCommand() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("cat <PATH> | grep <ARG> | sort", null)
        );

        IntroCard result = calculator.calculate(commands, 100, SEOUL);

        // cat, grep, sort = 3 distinct commands
        assertThat(result.distinctCommands()).isEqualTo(3);
    }

    @Test
    void calculate_sameCommandMultipleTimes_countsOnce() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("git status", null),
                new CommandEntry("git commit -m <ARG>", null)
        );

        IntroCard result = calculator.calculate(commands, 100, SEOUL);

        // Only "git" (appears in all)
        assertThat(result.distinctCommands()).isEqualTo(1);
    }
}
