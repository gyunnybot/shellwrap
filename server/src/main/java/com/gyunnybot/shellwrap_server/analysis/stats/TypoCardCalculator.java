package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.stats.card.TypoCard;
import com.gyunnybot.shellwrap_server.analysis.stats.util.DamerauLevenshtein;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 카드 4: 오타 계산기.
 *
 * 필터 순서 (가벼운 조건 먼저):
 * 1. 오타 3회 이상
 * 2. 원래 명령어가 10배 이상 (횟수 조건)
 * 3. 길이 차이 필터
 * 4. 거리 계산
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
        TypoCandidate bestTypo = null;

        for (String typo : notInstalled) {
            int typoCount = commandCounts.getOrDefault(typo, 0);

            // 필터 1: 3회 미만이면 제외
            if (typoCount < MIN_TYPO_COUNT) {
                continue;
            }

            // 이 오타에 대한 최적의 intended 찾기
            IntendedCandidate bestIntended = null;

            for (String intended : installed) {
                int intendedCount = commandCounts.getOrDefault(intended, 0);

                // 필터 2: 원래 명령어가 오타보다 10배 이상 많이 쓰여야 함
                if (intendedCount < typoCount * MIN_RATIO) {
                    continue;
                }

                // 필터 3: 길이 차이로 빠르게 제외
                if (DamerauLevenshtein.cannotBeTypoByLength(typo, intended)) {
                    continue;
                }

                // 필터 4: 거리 계산
                int distance = DamerauLevenshtein.typoDistance(typo, intended);
                if (distance < 0) {
                    continue;
                }

                // intended 후보 비교: 거리 → 횟수 → 알파벳순
                IntendedCandidate candidate = new IntendedCandidate(intended, intendedCount, distance);
                if (bestIntended == null || candidate.isBetterThan(bestIntended)) {
                    bestIntended = candidate;
                }
            }

            // 이 오타에 적합한 intended를 찾았으면 최적 오타와 비교
            if (bestIntended != null) {
                TypoCandidate typoCandidate = new TypoCandidate(
                        typo, bestIntended.intended, typoCount, bestIntended.intendedCount);

                if (bestTypo == null || typoCandidate.isBetterThan(bestTypo)) {
                    bestTypo = typoCandidate;
                }
            }
        }

        if (bestTypo == null) {
            return null;
        }

        return new TypoCard(bestTypo.typo, bestTypo.intended, bestTypo.typoCount, bestTypo.intendedCount);
    }

    /**
     * intended 후보 비교용.
     * 비교 순서: 거리 가까운 것 → 횟수 많은 것 → 알파벳순
     */
    private record IntendedCandidate(String intended, int intendedCount, int distance) {

        boolean isBetterThan(IntendedCandidate other) {
            // 거리가 가까운 것 우선
            if (this.distance != other.distance) {
                return this.distance < other.distance;
            }
            // 횟수가 많은 것 우선
            if (this.intendedCount != other.intendedCount) {
                return this.intendedCount > other.intendedCount;
            }
            // 알파벳순
            return this.intended.compareTo(other.intended) < 0;
        }
    }

    /**
     * 오타 후보 비교용.
     * 비교 순서: typoCount 많은 것 → intendedCount 많은 것 → 오타 알파벳순
     */
    private record TypoCandidate(String typo, String intended, int typoCount, int intendedCount) {

        boolean isBetterThan(TypoCandidate other) {
            // typoCount가 많은 것 우선
            if (this.typoCount != other.typoCount) {
                return this.typoCount > other.typoCount;
            }
            // intendedCount가 많은 것 우선
            if (this.intendedCount != other.intendedCount) {
                return this.intendedCount > other.intendedCount;
            }
            // 오타 알파벳순
            return this.typo.compareTo(other.typo) < 0;
        }
    }
}
