package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.stats.card.TypeCard;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class TypeCardCalculatorTest {

    private final TypeCardCalculator calculator = new TypeCardCalculator();

    @Test
    void calculate_gitDominant_returnsGitType() {
        // git: 50, npm: 20, other: 30 → git is 50% of categorized
        Map<String, Integer> commandCounts = Map.of(
                "git", 50,
                "npm", 20,
                "cat", 30  // uncategorized
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("Git 장인형");
        assertThat(result.category()).isEqualTo("버전 관리");
    }

    @Test
    void calculate_dockerDominant_returnsInfraType() {
        Map<String, Integer> commandCounts = Map.of(
                "docker", 50,
                "kubectl", 20,
                "git", 10
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("인프라 지휘관형");
        assertThat(result.category()).isEqualTo("컨테이너·인프라");
    }

    @Test
    void calculate_npmDominant_returnsJsType() {
        Map<String, Integer> commandCounts = Map.of(
                "npm", 50,
                "node", 20,
                "git", 10
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("패키지 수집가형");
        assertThat(result.category()).isEqualTo("JavaScript");
    }

    @Test
    void calculate_noCategoryOver30Percent_returnsAllRounder() {
        // Each category < 30%
        Map<String, Integer> commandCounts = Map.of(
                "git", 25,
                "npm", 25,
                "docker", 25,
                "python", 25
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("올라운더형");
    }

    @Test
    void calculate_lessThan20PercentCategorized_returnsNull() {
        // Most commands are uncategorized
        Map<String, Integer> commandCounts = Map.of(
                "git", 10,
                "cat", 50,
                "echo", 40
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNull();
    }

    @Test
    void calculate_emptyCommandCounts_returnsNull() {
        Map<String, Integer> commandCounts = Map.of();

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNull();
    }

    @Test
    void calculate_includesCategoryShares() {
        Map<String, Integer> commandCounts = Map.of(
                "git", 50,
                "npm", 30,
                "docker", 20
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.categoryShares()).isNotEmpty();
        assertThat(result.categoryShares()).containsKey("버전 관리");
        assertThat(result.categoryShares()).containsKey("JavaScript");
    }

    @Test
    void calculate_pythonDominant_returnsPythonType() {
        Map<String, Integer> commandCounts = Map.of(
                "python", 50,
                "pip", 30,
                "git", 10
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("파이썬 탐험가형");
        assertThat(result.category()).isEqualTo("Python");
    }

    @Test
    void calculate_javaDominant_returnsJavaType() {
        Map<String, Integer> commandCounts = Map.of(
                "gradle", 50,
                "./gradlew", 30,
                "java", 20
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("빌드 장인형");
        assertThat(result.category()).isEqualTo("Java");
    }

    @Test
    void calculate_sshDominant_returnsRemoteType() {
        Map<String, Integer> commandCounts = Map.of(
                "ssh", 50,
                "scp", 30,
                "rsync", 20
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("서버 순례자형");
        assertThat(result.category()).isEqualTo("원격 접속");
    }

    @Test
    void calculate_vimDominant_returnsEditorType() {
        Map<String, Integer> commandCounts = Map.of(
                "vim", 50,
                "nvim", 30,
                "git", 20
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("에디터 거주자형");
        assertThat(result.category()).isEqualTo("편집기");
    }

    // === 30% 경계 테스트 ===

    @Test
    void calculate_exactly30Percent_returnsSpecificType() {
        // git 30, npm 25, docker 25, python 20 → git이 정확히 30%로 최대
        Map<String, Integer> commandCounts = Map.of(
                "git", 30,
                "npm", 25,
                "docker", 25,
                "python", 20
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        // git이 30%로 최대이고 30% 이상이므로 Git 장인형
        assertThat(result.typeName()).isEqualTo("Git 장인형");
        assertThat(result.ratio()).isEqualTo(30);
    }

    @Test
    void calculate_29Percent_returnsAllRounder() {
        // git 29, npm 29, docker 29, python 13 → 모두 30% 미만
        Map<String, Integer> commandCounts = Map.of(
                "git", 29,
                "npm", 29,
                "docker", 29,
                "python", 13
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("올라운더형");
    }

    // === 20% 경계 테스트 ===

    @Test
    void calculate_exactly20PercentCategorized_returnsCard() {
        // git 20, others 80 → 분류된 명령어가 정확히 20%
        Map<String, Integer> commandCounts = Map.of(
                "git", 20,
                "cat", 40,
                "echo", 40
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.typeName()).isEqualTo("Git 장인형");
    }

    @Test
    void calculate_19PercentCategorized_returnsNull() {
        // git 19, others 81 → 분류된 명령어가 19% (20% 미만)
        Map<String, Integer> commandCounts = Map.of(
                "git", 19,
                "cat", 41,
                "echo", 40
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNull();
    }

    // === uncategorizedRatio 테스트 ===

    @Test
    void calculate_includesUncategorizedRatio() {
        // git 60, others 40 → uncategorizedRatio = 40%
        Map<String, Integer> commandCounts = Map.of(
                "git", 60,
                "cat", 20,
                "echo", 20
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.uncategorizedRatio()).isEqualTo(40);
    }

    @Test
    void calculate_allCategorized_uncategorizedRatioIsZero() {
        // 모두 분류된 명령어
        Map<String, Integer> commandCounts = Map.of(
                "git", 50,
                "npm", 30,
                "docker", 20
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        assertThat(result.uncategorizedRatio()).isEqualTo(0);
    }

    // === categoryShares 정렬 테스트 ===

    @Test
    void calculate_categorySharesSortedByCount() {
        // docker 50%, git 30%, npm 20% 순서로 정렬되어야 함
        Map<String, Integer> commandCounts = Map.of(
                "git", 30,
                "npm", 20,
                "docker", 50
        );

        TypeCard result = calculator.calculate(commandCounts);

        assertThat(result).isNotNull();
        // LinkedHashMap이므로 순서 유지
        var keys = result.categoryShares().keySet().toArray(new String[0]);
        assertThat(keys[0]).isEqualTo("컨테이너·인프라"); // 50%
        assertThat(keys[1]).isEqualTo("버전 관리");       // 30%
        assertThat(keys[2]).isEqualTo("JavaScript");     // 20%
    }
}
