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
}
