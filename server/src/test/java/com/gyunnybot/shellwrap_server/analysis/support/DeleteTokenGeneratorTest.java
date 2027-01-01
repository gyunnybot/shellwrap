package com.gyunnybot.shellwrap_server.analysis.support;

import org.junit.jupiter.api.Test;

import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class DeleteTokenGeneratorTest {

    private final DeleteTokenGenerator generator = new DeleteTokenGenerator();

    @Test
    void generate_startsWithPrefix() {
        String token = generator.generate();

        assertThat(token).startsWith("dt_");
    }

    @Test
    void generate_hasCorrectFormat() {
        String token = generator.generate();

        // dt_ + 32바이트 base64url (패딩 없음) = dt_ + 43자
        assertThat(token).hasSize(3 + 43);
        // base64url 문자: A-Z, a-z, 0-9, -, _
        assertThat(token.substring(3)).matches(Pattern.compile("^[A-Za-z0-9_-]+$"));
    }

    @Test
    void hash_returnsSha256HexString() {
        String token = generator.generate();
        String hash = generator.hash(token);

        // SHA-256 = 32바이트 = 64자 hex
        assertThat(hash).hasSize(64);
        assertThat(hash).matches(Pattern.compile("^[a-f0-9]+$"));
    }

    @Test
    void hash_differentFromOriginalToken() {
        String token = generator.generate();
        String hash = generator.hash(token);

        assertThat(hash).isNotEqualTo(token);
        assertThat(hash).doesNotContain("dt_");
    }

    @Test
    void hash_sameTokenProducesSameHash() {
        String token = generator.generate();
        String hash1 = generator.hash(token);
        String hash2 = generator.hash(token);

        assertThat(hash1).isEqualTo(hash2);
    }

    @Test
    void hash_differentTokensProduceDifferentHashes() {
        String token1 = generator.generate();
        String token2 = generator.generate();

        String hash1 = generator.hash(token1);
        String hash2 = generator.hash(token2);

        assertThat(hash1).isNotEqualTo(hash2);
    }

    @Test
    void verify_returnsTrueForMatchingToken() {
        String token = generator.generate();
        String hash = generator.hash(token);

        assertThat(generator.verify(token, hash)).isTrue();
    }

    @Test
    void verify_returnsFalseForWrongToken() {
        String token1 = generator.generate();
        String token2 = generator.generate();
        String hash1 = generator.hash(token1);

        assertThat(generator.verify(token2, hash1)).isFalse();
    }

    @Test
    void verify_returnsFalseForTamperedHash() {
        String token = generator.generate();
        String hash = generator.hash(token);
        String tamperedHash = "0" + hash.substring(1);

        assertThat(generator.verify(token, tamperedHash)).isFalse();
    }
}
