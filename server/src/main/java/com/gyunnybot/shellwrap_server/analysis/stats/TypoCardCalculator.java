package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.stats.card.TypoCard;
import com.gyunnybot.shellwrap_server.analysis.stats.util.DamerauLevenshtein;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 카드 4: 오타 계산기.
 */
public class TypoCardCalculator {

    /**
     * 카드 표시 최소 조건: 오타가 3회 이상 등장
     */
    private static final int MIN_TYPO_COUNT = 3;

    /**
     * 원래 명령어가 오타보다 몇 배 이상 많이 쓰여야 하는지
     */
    private static final int MIN_RATIO = 10;

    /**
     * 오타 카드를 계산한다.
     *
     * @param commandCounts        명령어별 횟수 (Top5CardCalculator에서 계산)
     * @param notInstalledCommands 설치되지 않은 명령어 목록 (CLI가 확인)
     * @return TypoCard, 조건 미충족 시 null
     */
    public TypoCard calculate(Map<String, Integer> commandCounts, List<String> notInstalledCommands) {
        if (commandCounts.isEmpty() || notInstalledCommands == null || notInstalledCommands.isEmpty()) {
            return null;
        }

        // 설치되지 않은 명령어 집합
        Set<String> notInstalled = new HashSet<>(notInstalledCommands);

        // 설치된 명령어 = 기록에 있고 notInstalled에 없는 것
        Set<String> installed = new HashSet<>(commandCounts.keySet());
        installed.removeAll(notInstalled);

        // 최적의 오타 찾기
        TypoCandidate best = null;

        for (String typo : notInstalled) {
            int typoCount = commandCounts.getOrDefault(typo, 0);

            // 3회 미만이면 제외
            if (typoCount < MIN_TYPO_COUNT) {
                continue;
            }

            // 설치된 명령어 중 가장 비슷한 것 찾기
            for (String intended : installed) {
                if (DamerauLevenshtein.isTypo(typo, intended)) {
                    int intendedCount = commandCounts.getOrDefault(intended, 0);

                    // 원래 명령어가 오타보다 10배 이상 많이 쓰여야 함
                    if (intendedCount >= typoCount * MIN_RATIO) {
                        TypoCandidate candidate = new TypoCandidate(typo, intended, typoCount, intendedCount);

                        if (best == null || candidate.compareTo(best) > 0) {
                            best = candidate;
                        }
                    }
                }
            }
        }

        if (best == null) {
            return null;
        }

        return new TypoCard(best.typo, best.intended, best.typoCount, best.intendedCount);
    }

    /**
     * 오타 후보 비교용 내부 클래스.
     * typoCount가 높은 것이 우선.
     */
    private record TypoCandidate(
            String typo,
            String intended,
            int typoCount,
            int intendedCount
    ) implements Comparable<TypoCandidate> {

        @Override
        public int compareTo(TypoCandidate other) {
            // typoCount 내림차순
            int cmp = Integer.compare(this.typoCount, other.typoCount);
            if (cmp != 0) return cmp;

            // 동점이면 typo 알파벳순
            return this.typo.compareTo(other.typo);
        }
    }
}
