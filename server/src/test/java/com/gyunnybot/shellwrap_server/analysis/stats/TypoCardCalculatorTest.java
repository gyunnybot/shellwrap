package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.stats.card.TypoCard;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TypoCardCalculatorTest {

    private final TypoCardCalculator calculator = new TypoCardCalculator();

    @Test
    void calculate_validTypo_returnsTypoCard() {
        // gti is a typo of git (transposition)
        // git used 100 times, gti used 5 times (ratio > 10)
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 5,
                "npm", 50
        );
        List<String> notInstalled = List.of("gti");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("gti");
        assertThat(result.intended()).isEqualTo("git");
        assertThat(result.typoCount()).isEqualTo(5);
        assertThat(result.intendedCount()).isEqualTo(100);
    }

    @Test
    void calculate_typoCountLessThan3_returnsNull() {
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 2  // less than minimum 3
        );
        List<String> notInstalled = List.of("gti");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_ratioLessThan10_returnsNull() {
        Map<String, Integer> commandCounts = Map.of(
                "git", 30,  // 30 / 5 = 6x (less than 10x)
                "gti", 5
        );
        List<String> notInstalled = List.of("gti");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_notSimilar_returnsNull() {
        // "cat" is not similar to "git" (distance > allowed)
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "cat", 5  // not a typo of git
        );
        List<String> notInstalled = List.of("cat");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_installedCommand_notConsideredTypo() {
        // gti is not in notInstalled list, so it's considered installed
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 5
        );
        List<String> notInstalled = List.of(); // gti not in list

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_multipleTypos_returnsHighestCount() {
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 5,
                "docker", 200,
                "dokcer", 10  // higher count
        );
        List<String> notInstalled = List.of("gti", "dokcer");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("dokcer");
        assertThat(result.typoCount()).isEqualTo(10);
    }

    @Test
    void calculate_emptyNotInstalled_returnsNull() {
        Map<String, Integer> commandCounts = Map.of("git", 100);
        List<String> notInstalled = List.of();

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_nullNotInstalled_returnsNull() {
        Map<String, Integer> commandCounts = Map.of("git", 100);

        TypoCard result = calculator.calculate(commandCounts, null);

        assertThat(result).isNull();
    }

    @Test
    void calculate_emptyCommandCounts_returnsNull() {
        Map<String, Integer> commandCounts = Map.of();
        List<String> notInstalled = List.of("gti");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }
}
