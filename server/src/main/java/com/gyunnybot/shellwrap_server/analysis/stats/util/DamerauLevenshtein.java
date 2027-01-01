package com.gyunnybot.shellwrap_server.analysis.stats.util;

/**
 * Damerau-Levenshtein 거리 계산.
 * 삽입, 삭제, 치환, 인접 글자 교환(transposition)을 모두 거리 1로 계산한다.
 */
public final class DamerauLevenshtein {

    private DamerauLevenshtein() {
    }

    /**
     * 두 문자열 사이의 Damerau-Levenshtein 거리를 계산한다.
     *
     * @param s1 첫 번째 문자열
     * @param s2 두 번째 문자열
     * @return 편집 거리 (transposition도 거리 1)
     */
    public static int distance(String s1, String s2) {
        if (s1 == null || s2 == null) {
            return s1 == s2 ? 0 : Integer.MAX_VALUE;
        }

        int len1 = s1.length();
        int len2 = s2.length();

        if (len1 == 0) return len2;
        if (len2 == 0) return len1;

        // dp[i][j] = s1의 처음 i글자와 s2의 처음 j글자 사이의 거리
        int[][] dp = new int[len1 + 1][len2 + 1];

        // 초기화
        for (int i = 0; i <= len1; i++) {
            dp[i][0] = i;
        }
        for (int j = 0; j <= len2; j++) {
            dp[0][j] = j;
        }

        // DP 계산
        for (int i = 1; i <= len1; i++) {
            for (int j = 1; j <= len2; j++) {
                int cost = (s1.charAt(i - 1) == s2.charAt(j - 1)) ? 0 : 1;

                // 삽입, 삭제, 치환 중 최소
                dp[i][j] = Math.min(
                        Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                        dp[i - 1][j - 1] + cost
                );

                // Transposition (인접 글자 교환)
                if (i > 1 && j > 1
                        && s1.charAt(i - 1) == s2.charAt(j - 2)
                        && s1.charAt(i - 2) == s2.charAt(j - 1)) {
                    dp[i][j] = Math.min(dp[i][j], dp[i - 2][j - 2] + cost);
                }
            }
        }

        return dp[len1][len2];
    }

    /**
     * 오타 판단을 위한 최대 허용 거리를 반환한다.
     * 원래 명령어(intended) 길이 기준:
     * - 1~4글자: 거리 1
     * - 5글자 이상: 거리 2
     *
     * @param intendedLength 원래 명령어 길이
     * @return 최대 허용 거리
     */
    public static int maxDistanceForTypo(int intendedLength) {
        return intendedLength <= 4 ? 1 : 2;
    }

    /**
     * 길이 차이만으로 오타 가능성이 없는지 빠르게 판단한다.
     * 길이 차이가 허용 거리를 초과하면 거리 계산 없이 false 반환.
     *
     * @param typo     오타로 의심되는 단어
     * @param intended 원래 단어
     * @return 길이 차이로 인해 오타일 수 없으면 true
     */
    public static boolean cannotBeTypoByLength(String typo, String intended) {
        if (typo == null || intended == null) {
            return true;
        }
        int lenDiff = Math.abs(typo.length() - intended.length());
        int maxDist = maxDistanceForTypo(intended.length());
        return lenDiff > maxDist;
    }

    /**
     * 두 단어가 오타 관계인지 판단한다.
     *
     * @param typo     오타로 의심되는 단어
     * @param intended 원래 단어
     * @return 오타로 판단되면 true
     */
    public static boolean isTypo(String typo, String intended) {
        if (typo == null || intended == null || typo.equals(intended)) {
            return false;
        }

        // 길이 필터링: 거리 계산 전에 빠르게 제외
        if (cannotBeTypoByLength(typo, intended)) {
            return false;
        }

        int dist = distance(typo, intended);
        int maxDist = maxDistanceForTypo(intended.length());

        return dist <= maxDist;
    }

    /**
     * 두 단어 사이의 거리를 계산하고, 오타 관계이면 거리를 반환한다.
     *
     * @param typo     오타로 의심되는 단어
     * @param intended 원래 단어
     * @return 오타이면 거리 (1 또는 2), 아니면 -1
     */
    public static int typoDistance(String typo, String intended) {
        if (typo == null || intended == null || typo.equals(intended)) {
            return -1;
        }

        if (cannotBeTypoByLength(typo, intended)) {
            return -1;
        }

        int dist = distance(typo, intended);
        int maxDist = maxDistanceForTypo(intended.length());

        return dist <= maxDist ? dist : -1;
    }
}
