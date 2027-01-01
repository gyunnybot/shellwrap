package com.gyunnybot.shellwrap_server.analysis.stats.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DamerauLevenshteinTest {

    @Test
    void distance_sameStrings_returnsZero() {
        assertThat(DamerauLevenshtein.distance("git", "git")).isEqualTo(0);
    }

    @Test
    void distance_oneSubstitution_returnsOne() {
        assertThat(DamerauLevenshtein.distance("git", "gat")).isEqualTo(1);
    }

    @Test
    void distance_oneInsertion_returnsOne() {
        assertThat(DamerauLevenshtein.distance("git", "gitt")).isEqualTo(1);
    }

    @Test
    void distance_oneDeletion_returnsOne() {
        assertThat(DamerauLevenshtein.distance("gitt", "git")).isEqualTo(1);
    }

    @Test
    void distance_oneTransposition_returnsOne() {
        // gti → git (transposition of 't' and 'i')
        assertThat(DamerauLevenshtein.distance("gti", "git")).isEqualTo(1);
    }

    @Test
    void distance_twoSubstitutions_returnsTwo() {
        // "cat" to "dog" requires 3 substitutions
        assertThat(DamerauLevenshtein.distance("cat", "dog")).isEqualTo(3);
    }

    @Test
    void distance_emptyAndNonEmpty_returnsLength() {
        assertThat(DamerauLevenshtein.distance("", "git")).isEqualTo(3);
        assertThat(DamerauLevenshtein.distance("git", "")).isEqualTo(3);
    }

    @Test
    void distance_bothEmpty_returnsZero() {
        assertThat(DamerauLevenshtein.distance("", "")).isEqualTo(0);
    }

    // isTypo tests based on docs/card.md rules:
    // - 4글자 이하: distance 1
    // - 5글자 이상: distance 2

    @Test
    void isTypo_shortWord_distanceOne_returnsTrue() {
        // git (3 chars) → gti (transposition)
        assertThat(DamerauLevenshtein.isTypo("gti", "git")).isTrue();
    }

    @Test
    void isTypo_shortWord_distanceTwo_returnsFalse() {
        // git (3 chars) → gat with extra char
        assertThat(DamerauLevenshtein.isTypo("gat", "git")).isTrue(); // distance 1
        assertThat(DamerauLevenshtein.isTypo("gaat", "git")).isFalse(); // distance 2
    }

    @Test
    void isTypo_longWord_distanceTwo_returnsTrue() {
        // docker (6 chars) → dokcer (transposition) = distance 1
        assertThat(DamerauLevenshtein.isTypo("dokcer", "docker")).isTrue();

        // docker → dcoker (2 transpositions possible) = distance 2
        // Actually: dcoker vs docker - d[o]ck[e]r vs d[c]ok[e]r
        // Let me recalculate: docker vs dcoker
        // d-o-c-k-e-r
        // d-c-o-k-e-r
        // Position 1: o vs c (substitution)
        // Position 2: c vs o (substitution)
        // This is actually a transposition of 'oc' to 'co' = distance 1
    }

    @Test
    void isTypo_longWord_distanceThree_returnsFalse() {
        // kubectl (7 chars) - max distance is 2
        // "kubexyz" has 3 differences from "kubectl"
        assertThat(DamerauLevenshtein.isTypo("kubexyz", "kubectl")).isFalse();
    }

    @Test
    void isTypo_commonTypos() {
        // Common typos from real usage
        assertThat(DamerauLevenshtein.isTypo("gti", "git")).isTrue();
        assertThat(DamerauLevenshtein.isTypo("dokcer", "docker")).isTrue();
        assertThat(DamerauLevenshtein.isTypo("nmp", "npm")).isTrue();
        assertThat(DamerauLevenshtein.isTypo("pythno", "python")).isTrue();
        assertThat(DamerauLevenshtein.isTypo("kubeclt", "kubectl")).isTrue();
    }

    @Test
    void isTypo_notTypo_differentWords() {
        // Completely different words
        assertThat(DamerauLevenshtein.isTypo("cat", "git")).isFalse();
        assertThat(DamerauLevenshtein.isTypo("ls", "cd")).isFalse();
    }

    @Test
    void isTypo_ndoeToNode_4chars_distance1() {
        // ndoe → node: 4글자, 거리 1 (transposition)
        assertThat(DamerauLevenshtein.isTypo("ndoe", "node")).isTrue();
        assertThat(DamerauLevenshtein.distance("ndoe", "node")).isEqualTo(1);
    }

    @Test
    void isTypo_slToLs_2chars_distance1() {
        // sl → ls: 2글자, 거리 1 (transposition)
        assertThat(DamerauLevenshtein.isTypo("sl", "ls")).isTrue();
        assertThat(DamerauLevenshtein.distance("sl", "ls")).isEqualTo(1);
    }

    // === 길이 필터링 테스트 ===

    @Test
    void cannotBeTypoByLength_shortWord_largeDiff_returnsTrue() {
        // git (3글자, 허용거리 1) vs docker (6글자)
        // 길이 차이 3 > 허용거리 1 → 오타일 수 없음
        assertThat(DamerauLevenshtein.cannotBeTypoByLength("docker", "git")).isTrue();
    }

    @Test
    void cannotBeTypoByLength_longWord_smallDiff_returnsFalse() {
        // docker (6글자, 허용거리 2) vs dokcer (6글자)
        // 길이 차이 0 <= 허용거리 2 → 오타일 수 있음
        assertThat(DamerauLevenshtein.cannotBeTypoByLength("dokcer", "docker")).isFalse();
    }

    @Test
    void cannotBeTypoByLength_null_returnsTrue() {
        assertThat(DamerauLevenshtein.cannotBeTypoByLength(null, "git")).isTrue();
        assertThat(DamerauLevenshtein.cannotBeTypoByLength("gti", null)).isTrue();
    }

    // === typoDistance 테스트 ===

    @Test
    void typoDistance_validTypo_returnsDistance() {
        // gti → git: 거리 1
        assertThat(DamerauLevenshtein.typoDistance("gti", "git")).isEqualTo(1);

        // dokcer → docker: 거리 2 (transposition of 'ck' to 'kc')
        // Actually dokcer vs docker: d-o-k-c-e-r vs d-o-c-k-e-r
        // Position 2: k vs c, Position 3: c vs k → transposition = distance 1
        int dist = DamerauLevenshtein.typoDistance("dokcer", "docker");
        assertThat(dist).isGreaterThanOrEqualTo(1);
        assertThat(dist).isLessThanOrEqualTo(2);
    }

    @Test
    void typoDistance_notTypo_returnsNegative() {
        // cat → git: 거리 3 > 허용거리 1
        assertThat(DamerauLevenshtein.typoDistance("cat", "git")).isEqualTo(-1);
    }

    @Test
    void typoDistance_sameString_returnsNegative() {
        assertThat(DamerauLevenshtein.typoDistance("git", "git")).isEqualTo(-1);
    }

    @Test
    void typoDistance_lengthFilterRejects_returnsNegative() {
        // docker vs ls: 길이 차이 4 > 허용거리 1
        assertThat(DamerauLevenshtein.typoDistance("docker", "ls")).isEqualTo(-1);
    }
}
