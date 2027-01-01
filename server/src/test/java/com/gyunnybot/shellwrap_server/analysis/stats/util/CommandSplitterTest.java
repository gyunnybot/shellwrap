package com.gyunnybot.shellwrap_server.analysis.stats.util;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CommandSplitterTest {

    // split() tests - returns full command strings split by operators

    @Test
    void split_singleCommand_returnsSingleCommand() {
        assertThat(CommandSplitter.split("git status")).containsExactly("git status");
    }

    @Test
    void split_pipeOperator_splitsBothCommands() {
        assertThat(CommandSplitter.split("cat <PATH> | grep <ARG>"))
                .containsExactly("cat <PATH>", "grep <ARG>");
    }

    @Test
    void split_andOperator_splitsBothCommands() {
        assertThat(CommandSplitter.split("mkdir <ARG> && cd <ARG>"))
                .containsExactly("mkdir <ARG>", "cd <ARG>");
    }

    @Test
    void split_orOperator_splitsBothCommands() {
        assertThat(CommandSplitter.split("test <ARG> || echo <ARG>"))
                .containsExactly("test <ARG>", "echo <ARG>");
    }

    @Test
    void split_semicolonOperator_splitsBothCommands() {
        assertThat(CommandSplitter.split("echo <ARG> ; ls"))
                .containsExactly("echo <ARG>", "ls");
    }

    @Test
    void split_backgroundOperator_splitsBothCommands() {
        assertThat(CommandSplitter.split("sleep <ARG> & echo <ARG>"))
                .containsExactly("sleep <ARG>", "echo <ARG>");
    }

    @Test
    void split_multiplePipes_splitsAllCommands() {
        assertThat(CommandSplitter.split("cat <PATH> | grep <ARG> | sort | uniq"))
                .containsExactly("cat <PATH>", "grep <ARG>", "sort", "uniq");
    }

    @Test
    void split_mixedOperators_splitsAllCommands() {
        assertThat(CommandSplitter.split("git add <PATH> && git commit -m <ARG> || echo <ARG>"))
                .containsExactly("git add <PATH>", "git commit -m <ARG>", "echo <ARG>");
    }

    @Test
    void split_emptyString_returnsEmpty() {
        assertThat(CommandSplitter.split("")).isEmpty();
    }

    @Test
    void split_onlySpaces_returnsEmpty() {
        assertThat(CommandSplitter.split("   ")).isEmpty();
    }

    @Test
    void split_pipeBetweenOperator_splitsProperly() {
        // |& is a bash pipe with stderr
        assertThat(CommandSplitter.split("cmd1 |& cmd2"))
                .containsExactly("cmd1", "cmd2");
    }

    // extractCommandName() tests - extracts command name from command string

    @Test
    void extractCommandName_simpleCommand_returnsName() {
        assertThat(CommandSplitter.extractCommandName("git status")).isEqualTo("git");
    }

    @Test
    void extractCommandName_skipsSudo_returnsActualCommand() {
        assertThat(CommandSplitter.extractCommandName("sudo apt install <ARG>")).isEqualTo("apt");
    }

    @Test
    void extractCommandName_skipsEnvVar_returnsActualCommand() {
        assertThat(CommandSplitter.extractCommandName("NODE_ENV=production npm start")).isEqualTo("npm");
    }

    @Test
    void extractCommandName_dockerCompose_returnsDocker() {
        assertThat(CommandSplitter.extractCommandName("docker compose up -d")).isEqualTo("docker");
    }

    @Test
    void extractCommandName_pathPlaceholder_returnsPlaceholder() {
        // <PATH> is returned as-is (shouldExclude handles filtering)
        assertThat(CommandSplitter.extractCommandName("<PATH>")).isEqualTo("<PATH>");
    }

    @Test
    void extractCommandName_argPlaceholder_returnsPlaceholder() {
        assertThat(CommandSplitter.extractCommandName("<ARG>")).isEqualTo("<ARG>");
    }

    // shouldExclude() tests

    @Test
    void shouldExclude_pathPlaceholder_returnsTrue() {
        assertThat(CommandSplitter.shouldExclude("<PATH>")).isTrue();
    }

    @Test
    void shouldExclude_argPlaceholder_returnsTrue() {
        assertThat(CommandSplitter.shouldExclude("<ARG>")).isTrue();
    }

    @Test
    void shouldExclude_normalCommand_returnsFalse() {
        assertThat(CommandSplitter.shouldExclude("git")).isFalse();
    }

    @Test
    void shouldExclude_null_returnsTrue() {
        assertThat(CommandSplitter.shouldExclude(null)).isTrue();
    }
}
