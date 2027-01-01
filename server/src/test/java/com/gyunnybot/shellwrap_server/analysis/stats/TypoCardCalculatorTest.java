package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.stats.card.TypoCard;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TypoCardCalculatorTest {

    private final TypoCardCalculator calculator = new TypoCardCalculator();

    // === 잡아야 하는 오타 ===

    @Test
    void calculate_gtiToGit_catches() {
        // gti → git (transposition, 거리 1)
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 5
        );
        List<String> notInstalled = List.of("gti");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("gti");
        assertThat(result.intended()).isEqualTo("git");
    }

    @Test
    void calculate_slToLs_catches() {
        // sl → ls (transposition, 거리 1)
        Map<String, Integer> commandCounts = Map.of(
                "ls", 100,
                "sl", 5
        );
        List<String> notInstalled = List.of("sl");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("sl");
        assertThat(result.intended()).isEqualTo("ls");
    }

    @Test
    void calculate_dokcerToDocker_catches() {
        // dokcer → docker (거리 2, 6글자이므로 허용)
        Map<String, Integer> commandCounts = Map.of(
                "docker", 100,
                "dokcer", 5
        );
        List<String> notInstalled = List.of("dokcer");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("dokcer");
        assertThat(result.intended()).isEqualTo("docker");
    }

    @Test
    void calculate_ndoeToNode_catches() {
        // ndoe → node (transposition, 거리 1, 4글자)
        Map<String, Integer> commandCounts = Map.of(
                "node", 100,
                "ndoe", 5
        );
        List<String> notInstalled = List.of("ndoe");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("ndoe");
        assertThat(result.intended()).isEqualTo("node");
    }

    // === 잡으면 안 되는 경우 ===

    @Test
    void calculate_lsAndCd_shortNameDistance2_returnsNull() {
        // ls와 cd는 거리 2이고, 2글자이므로 허용 거리 1 초과
        Map<String, Integer> commandCounts = Map.of(
                "ls", 100,
                "cd", 5
        );
        List<String> notInstalled = List.of("cd");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_ratioLessThan10_returnsNull() {
        // git 30회, gti 5회 → 6배 (10배 미만)
        Map<String, Integer> commandCounts = Map.of(
                "git", 30,
                "gti", 5
        );
        List<String> notInstalled = List.of("gti");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_typoCountOnly2_returnsNull() {
        // 2회만 나온 오타는 제외
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 2
        );
        List<String> notInstalled = List.of("gti");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    @Test
    void calculate_notInNotInstalledList_returnsNull() {
        // notInstalledCommands에 없으면 설치된 것으로 간주
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 5
        );
        List<String> notInstalled = List.of(); // gti 없음

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }

    // === intended 선택 규칙 ===

    @Test
    void calculate_multipleIntended_picksHigherCount() {
        // cst → cat(거리1, 100회) vs cut(거리1, 50회)
        // 거리 같으면 횟수 많은 cat 선택
        Map<String, Integer> commandCounts = Map.of(
                "cat", 100,
                "cut", 50,
                "cst", 5
        );
        List<String> notInstalled = List.of("cst");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("cst");
        assertThat(result.intended()).isEqualTo("cat");
    }

    @Test
    void calculate_multipleIntended_sameCount_picksAlphabetical() {
        // cst → cat(거리1, 100회) vs cut(거리1, 100회)
        // 거리·횟수 같으면 알파벳순 cat 선택
        Map<String, Integer> commandCounts = Map.of(
                "cat", 100,
                "cut", 100,
                "cst", 5
        );
        List<String> notInstalled = List.of("cst");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("cst");
        assertThat(result.intended()).isEqualTo("cat");
    }

    // === 오타 선택 규칙 ===

    @Test
    void calculate_multipleTypos_picksHighestTypoCount() {
        // dokcer(10회) vs gti(5회) → dokcer 선택
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 5,
                "docker", 200,
                "dokcer", 10
        );
        List<String> notInstalled = List.of("gti", "dokcer");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("dokcer");
        assertThat(result.typoCount()).isEqualTo(10);
    }

    @Test
    void calculate_multipleTypos_sameTypoCount_picksHigherIntendedCount() {
        // gti(5회, git 100회) vs ndoe(5회, node 200회)
        // typoCount 같으면 intendedCount 많은 ndoe 선택
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "gti", 5,
                "node", 200,
                "ndoe", 5
        );
        List<String> notInstalled = List.of("gti", "ndoe");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("ndoe");
        assertThat(result.intendedCount()).isEqualTo(200);
    }

    @Test
    void calculate_multipleTypos_allSame_picksAlphabetical() {
        // gti(5회, git 100회) vs ndoe(5회, node 100회)
        // 모두 같으면 알파벳순 gti 선택
        Map<String, Integer> commandCounts = new HashMap<>();
        commandCounts.put("git", 100);
        commandCounts.put("gti", 5);
        commandCounts.put("node", 100);
        commandCounts.put("ndoe", 5);

        List<String> notInstalled = List.of("gti", "ndoe");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNotNull();
        assertThat(result.typo()).isEqualTo("gti");
    }

    // === 기타 엣지 케이스 ===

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

    @Test
    void calculate_notSimilarAtAll_returnsNull() {
        // xyz는 git과 전혀 비슷하지 않음
        Map<String, Integer> commandCounts = Map.of(
                "git", 100,
                "xyz", 5
        );
        List<String> notInstalled = List.of("xyz");

        TypoCard result = calculator.calculate(commandCounts, notInstalled);

        assertThat(result).isNull();
    }
}
