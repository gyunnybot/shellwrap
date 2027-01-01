package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.card.Top5Card;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class Top5CardCalculatorTest {

    private final Top5CardCalculator calculator = new Top5CardCalculator();

    @Test
    void calculate_moreThan5Commands_returnsTop5() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("git status", null),
                new CommandEntry("git status", null),
                new CommandEntry("npm install", null),
                new CommandEntry("npm install", null),
                new CommandEntry("docker ps", null),
                new CommandEntry("cd <PATH>", null),
                new CommandEntry("ls", null),
                new CommandEntry("cat <PATH>", null)
        );

        Top5Card result = calculator.calculate(commands);

        assertThat(result.items()).hasSize(5);
        assertThat(result.items().get(0).name()).isEqualTo("git");
        assertThat(result.items().get(0).count()).isEqualTo(3);
    }

    @Test
    void calculate_lessThan5Commands_returnsAll() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("npm install", null)
        );

        Top5Card result = calculator.calculate(commands);

        assertThat(result.items()).hasSize(2);
    }

    @Test
    void calculate_exactly3Commands_returns3() {
        // 명령어 종류가 3개뿐인 경우
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("git commit -m <ARG>", null),
                new CommandEntry("git push", null),
                new CommandEntry("npm install", null),
                new CommandEntry("npm install", null),
                new CommandEntry("docker ps", null)
        );

        Top5Card result = calculator.calculate(commands);

        assertThat(result.items()).hasSize(3);
        // git: 3회, npm: 2회, docker: 1회
        assertThat(result.items().get(0).name()).isEqualTo("git");
        assertThat(result.items().get(0).count()).isEqualTo(3);
        assertThat(result.items().get(1).name()).isEqualTo("npm");
        assertThat(result.items().get(1).count()).isEqualTo(2);
        assertThat(result.items().get(2).name()).isEqualTo("docker");
        assertThat(result.items().get(2).count()).isEqualTo(1);
    }

    @Test
    void calculate_sameCount_sortsByAlphabeticalOrder() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("npm install", null),
                new CommandEntry("git status", null)
        );

        Top5Card result = calculator.calculate(commands);

        // git comes before npm alphabetically
        assertThat(result.items().get(0).name()).isEqualTo("git");
        assertThat(result.items().get(1).name()).isEqualTo("npm");
    }

    @Test
    void calculate_multipleTies_sortsByAlphabeticalOrder() {
        // 동점 처리: 여러 명령어가 같은 횟수일 때 알파벳순
        List<CommandEntry> commands = List.of(
                new CommandEntry("zsh", null),
                new CommandEntry("bash", null),
                new CommandEntry("cat <PATH>", null),
                new CommandEntry("awk <ARG>", null)
        );

        Top5Card result = calculator.calculate(commands);

        // 모두 1회, 알파벳순: awk, bash, cat, zsh
        assertThat(result.items()).hasSize(4);
        assertThat(result.items().get(0).name()).isEqualTo("awk");
        assertThat(result.items().get(1).name()).isEqualTo("bash");
        assertThat(result.items().get(2).name()).isEqualTo("cat");
        assertThat(result.items().get(3).name()).isEqualTo("zsh");
    }

    @Test
    void calculate_excludesPlaceholders() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("<PATH>", null),
                new CommandEntry("<ARG>", null)
        );

        Top5Card result = calculator.calculate(commands);

        assertThat(result.items()).hasSize(1);
        assertThat(result.items().get(0).name()).isEqualTo("git");
    }

    @Test
    void calculate_pipelineCommands_countsEach() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("cat <PATH> | grep <ARG>", null),
                new CommandEntry("cat <PATH> | grep <ARG>", null)
        );

        Top5Card result = calculator.calculate(commands);

        // Both cat and grep should have count 2
        assertThat(result.items()).hasSize(2);
        assertThat(result.items().get(0).count()).isEqualTo(2);
        assertThat(result.items().get(1).count()).isEqualTo(2);
    }

    @Test
    void calculate_calculatesRatioCorrectly() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("git status", null),
                new CommandEntry("git status", null),
                new CommandEntry("git status", null),
                new CommandEntry("npm install", null)
        );

        Top5Card result = calculator.calculate(commands);

        // git: 4 out of 5 = 80%
        assertThat(result.items().get(0).ratio()).isEqualTo(80);
        // npm: 1 out of 5 = 20%
        assertThat(result.items().get(1).ratio()).isEqualTo(20);
    }

    @Test
    void getCommandCounts_returnsCorrectCounts() {
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", null),
                new CommandEntry("git commit -m <ARG>", null),
                new CommandEntry("npm install", null)
        );

        Map<String, Integer> counts = calculator.getCommandCounts(commands);

        assertThat(counts).containsEntry("git", 2);
        assertThat(counts).containsEntry("npm", 1);
    }
}
