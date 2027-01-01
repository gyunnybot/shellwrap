package com.gyunnybot.shellwrap_server.analysis.support;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisIdGeneratorTest {

    private final AnalysisIdGenerator generator = new AnalysisIdGenerator();

    @Test
    void generate_returnsLowercaseAlphanumeric20Characters() {
        String id = generator.generate();

        assertThat(id).hasSize(20);
        assertThat(id).matches(Pattern.compile("^[a-z0-9]+$"));
    }

    @Test
    void generate_10000Ids_noDuplicates() {
        Set<String> ids = new HashSet<>();
        int count = 10_000;

        for (int i = 0; i < count; i++) {
            String id = generator.generate();
            ids.add(id);
        }

        assertThat(ids).hasSize(count);
    }

    @Test
    void generate_multipleIds_allDifferent() {
        String id1 = generator.generate();
        String id2 = generator.generate();
        String id3 = generator.generate();

        assertThat(id1).isNotEqualTo(id2);
        assertThat(id2).isNotEqualTo(id3);
        assertThat(id1).isNotEqualTo(id3);
    }
}
