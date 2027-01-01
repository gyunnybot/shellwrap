package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.stats.card.SequenceCard;
import com.gyunnybot.shellwrap_server.analysis.stats.util.CommandSplitter;
import com.gyunnybot.shellwrap_server.analysis.stats.util.SubcommandDictionary;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 카드 5: 반복의 아이콘
 * 연달아 반복된 명령어 묶음을 찾는다.
 */
@Component
public class SequenceCardCalculator {

    private static final int MIN_SEQUENCE_LENGTH = 2;
    private static final int MAX_SEQUENCE_LENGTH = 5;
    private static final int MIN_REPEAT_COUNT = 5;
    private static final int MIN_RAW_OCCURRENCE = 5; // 조기 필터링
    private static final long SESSION_GAP_SECONDS = 30 * 60; // 30분
    private static final double SUBSET_THRESHOLD = 0.8;
    private static final int MAX_RESULTS = 3;

    private static final Set<String> EXCLUDED_COMMANDS = Set.of(
            "ls", "cd", "clear", "pwd", "echo", "cat"
    );

    /**
     * 반복 묶음을 계산한다.
     * @return 상위 3개 묶음, 또는 5회 미만이면 null
     */
    public List<SequenceCard> calculate(List<CommandEntry> commands, String timezone) {
        // 1. 전처리
        List<ProcessedCommand> processed = preprocess(commands, timezone);
        if (processed.isEmpty()) {
            return null;
        }

        // 2. 세션별로 묶음 수집
        Map<CanonicalSequence, SequenceData> sequenceMap = collectSequences(processed);
        if (sequenceMap.isEmpty()) {
            return null;
        }

        // 3. 출현 5회 미만 조기 필터링 + 겹치지 않게 횟수 계산
        Map<CanonicalSequence, SequenceResult> results = calculateCounts(sequenceMap);
        if (results.isEmpty()) {
            return null;
        }

        // 4. 부분집합 제거 (고리 포함)
        results = removeSubsets(results);
        if (results.isEmpty()) {
            return null;
        }

        // 5. 정렬 및 상위 3개 선택
        List<SequenceCard> topResults = selectTop(results, sequenceMap);

        // 6. 5회 미만 체크
        if (topResults.isEmpty() || topResults.get(0).repeatCount() < MIN_REPEAT_COUNT) {
            return null;
        }

        return topResults;
    }

    // ========== 1. 전처리 ==========

    private List<ProcessedCommand> preprocess(List<CommandEntry> rawCommands, String timezone) {
        List<ProcessedCommand> result = new ArrayList<>();

        // 1.1 연산자로 분리 + 세션 나누기 (제외 명령 포함)
        int currentSession = 0;
        Long lastTimestamp = null;

        for (CommandEntry rawCmd : rawCommands) {
            List<String> splitCommands = CommandSplitter.split(rawCmd.normalized());

            for (String normalized : splitCommands) {
                String cmdName = CommandSplitter.extractCommandName(normalized);
                if (cmdName == null || cmdName.startsWith("<")) {
                    continue; // <PATH>, <ARG>로 시작하면 스킵
                }

                // 세션 나누기 (모든 명령의 시각으로)
                if (rawCmd.timestamp() != null && lastTimestamp != null) {
                    long gap = rawCmd.timestamp() - lastTimestamp;
                    // 간격이 30분 초과이고 음수가 아니면 새 세션
                    if (gap > SESSION_GAP_SECONDS && gap > 0) {
                        currentSession++;
                    }
                }
                if (rawCmd.timestamp() != null) {
                    lastTimestamp = rawCmd.timestamp();
                }

                // 제외 명령 필터링
                if (EXCLUDED_COMMANDS.contains(cmdName)) {
                    continue;
                }

                // 비교 키 추출 (옵션, 자리표시자 제외)
                String compareKey = extractCompareKey(normalized);

                result.add(new ProcessedCommand(
                        compareKey,
                        normalized,
                        currentSession,
                        result.size()
                ));
            }
        }

        // 1.5 연속 중복 합치기
        return deduplicateConsecutive(result);
    }

    /**
     * 비교 키 추출: 명령어 + 서브커맨드만 유지, 옵션과 인자는 제외
     */
    private String extractCompareKey(String normalized) {
        return SubcommandDictionary.extractCompareKey(normalized);
    }

    /**
     * 연속 중복 합치기
     */
    private List<ProcessedCommand> deduplicateConsecutive(List<ProcessedCommand> commands) {
        if (commands.isEmpty()) {
            return commands;
        }

        List<ProcessedCommand> result = new ArrayList<>();
        ProcessedCommand prev = null;

        for (ProcessedCommand cmd : commands) {
            // 같은 세션에서 같은 compareKey면 스킵
            if (prev != null && prev.sessionId == cmd.sessionId
                    && prev.compareKey.equals(cmd.compareKey)) {
                continue;
            }
            result.add(cmd);
            prev = cmd;
        }

        // 위치 재계산
        List<ProcessedCommand> reindexed = new ArrayList<>();
        int pos = 0;
        int currentSession = -1;
        for (ProcessedCommand cmd : result) {
            if (cmd.sessionId != currentSession) {
                currentSession = cmd.sessionId;
                pos = 0;
            }
            reindexed.add(new ProcessedCommand(cmd.compareKey, cmd.normalized, cmd.sessionId, pos++));
        }
        return reindexed;
    }

    // ========== 2. 묶음 수집 ==========

    private Map<CanonicalSequence, SequenceData> collectSequences(List<ProcessedCommand> commands) {
        Map<CanonicalSequence, SequenceData> map = new HashMap<>();

        // 세션별로 그룹화
        Map<Integer, List<ProcessedCommand>> sessions = new LinkedHashMap<>();
        for (ProcessedCommand cmd : commands) {
            sessions.computeIfAbsent(cmd.sessionId, k -> new ArrayList<>()).add(cmd);
        }

        // 각 세션에서 슬라이딩 윈도우
        for (var entry : sessions.entrySet()) {
            int sessionId = entry.getKey();
            List<ProcessedCommand> session = entry.getValue();

            for (int len = MIN_SEQUENCE_LENGTH; len <= MAX_SEQUENCE_LENGTH; len++) {
                for (int start = 0; start <= session.size() - len; start++) {
                    List<String> keys = new ArrayList<>();
                    List<String> normalizedForms = new ArrayList<>();

                    for (int i = 0; i < len; i++) {
                        ProcessedCommand cmd = session.get(start + i);
                        keys.add(cmd.compareKey);
                        normalizedForms.add(cmd.normalized);
                    }

                    CanonicalSequence canonical = CanonicalSequence.from(keys);
                    SequenceData data = map.computeIfAbsent(canonical, k -> new SequenceData());

                    // 출현 기록 (회전별)
                    data.addOccurrence(keys, sessionId, start);

                    // 대표 형태 빈도
                    for (int i = 0; i < keys.size(); i++) {
                        data.addNormalizedForm(keys.get(i), normalizedForms.get(i));
                    }
                }
            }
        }

        return map;
    }

    // ========== 3. 횟수 계산 ==========

    private Map<CanonicalSequence, SequenceResult> calculateCounts(
            Map<CanonicalSequence, SequenceData> sequenceMap) {

        Map<CanonicalSequence, SequenceResult> results = new HashMap<>();

        for (var entry : sequenceMap.entrySet()) {
            CanonicalSequence canonical = entry.getKey();
            SequenceData data = entry.getValue();

            // 조기 필터링: 모든 회전의 출현 합이 5 미만이면 스킵
            int totalRawOccurrences = data.getTotalOccurrences();
            if (totalRawOccurrences < MIN_RAW_OCCURRENCE) {
                continue;
            }

            // 각 회전별로 겹치지 않게 최대 선택
            int maxCount = 0;
            List<String> bestRotation = null;

            for (var rotationEntry : data.occurrencesByRotation.entrySet()) {
                List<String> rotation = rotationEntry.getKey();
                List<Occurrence> occurrences = rotationEntry.getValue();

                int count = countNonOverlapping(occurrences, rotation.size());
                if (count > maxCount) {
                    maxCount = count;
                    bestRotation = rotation;
                }
            }

            if (maxCount >= MIN_RAW_OCCURRENCE && bestRotation != null) {
                results.put(canonical, new SequenceResult(bestRotation, maxCount));
            }
        }

        return results;
    }

    /**
     * 겹치지 않게 최대 선택 (Greedy)
     */
    private int countNonOverlapping(List<Occurrence> occurrences, int length) {
        // (sessionId, startPosition)으로 정렬
        List<Occurrence> sorted = new ArrayList<>(occurrences);
        sorted.sort(Comparator.comparingInt((Occurrence o) -> o.sessionId)
                .thenComparingInt(o -> o.startPosition));

        int count = 0;
        int lastSession = -1;
        int lastEnd = -1;

        for (Occurrence occ : sorted) {
            if (occ.sessionId != lastSession || occ.startPosition >= lastEnd) {
                count++;
                lastSession = occ.sessionId;
                lastEnd = occ.startPosition + length;
            }
        }

        return count;
    }

    // ========== 4. 부분집합 제거 ==========

    private Map<CanonicalSequence, SequenceResult> removeSubsets(
            Map<CanonicalSequence, SequenceResult> results) {

        // 길이 내림차순으로 정렬
        List<Map.Entry<CanonicalSequence, SequenceResult>> sorted = new ArrayList<>(results.entrySet());
        sorted.sort((a, b) -> {
            int lenCmp = Integer.compare(b.getKey().keys.size(), a.getKey().keys.size());
            if (lenCmp != 0) return lenCmp;
            return Integer.compare(b.getValue().count, a.getValue().count);
        });

        // 고리 부분집합 여부 저장 (무조건 제거 대상)
        Set<CanonicalSequence> ringSubsets = new HashSet<>();
        // 횟수 기반 비교를 위한 커버리지 맵
        Map<CanonicalSequence, Integer> subsetCoverage = new HashMap<>();

        // 1차: 긴 묶음에서 고리 부분집합 수집
        for (var entry : sorted) {
            List<String> bestRotation = entry.getValue().rotation;
            int count = entry.getValue().count;
            collectRingSubsets(bestRotation, ringSubsets);
            addSubsetsToMap(bestRotation, count, subsetCoverage);
        }

        Set<CanonicalSequence> removed = new HashSet<>();

        // 2차: 부분집합 제거 판단
        for (var entry : sorted) {
            CanonicalSequence canonical = entry.getKey();
            SequenceResult result = entry.getValue();
            int count = result.count;

            if (removed.contains(canonical)) {
                continue;
            }

            // 고리 부분집합은 무조건 제거 (횟수 무관)
            if (ringSubsets.contains(canonical)) {
                removed.add(canonical);
                continue;
            }

            // 횟수 기반 비교 (비고리 부분집합)
            Integer coveringCount = subsetCoverage.get(canonical);
            if (coveringCount != null && coveringCount >= count * SUBSET_THRESHOLD) {
                removed.add(canonical);
            }
        }

        // 제거되지 않은 것만 반환
        Map<CanonicalSequence, SequenceResult> filtered = new HashMap<>();
        for (var entry : results.entrySet()) {
            if (!removed.contains(entry.getKey())) {
                filtered.put(entry.getKey(), entry.getValue());
            }
        }

        return filtered;
    }

    /**
     * 긴 묶음에서 고리 부분집합을 수집한다 (무조건 제거 대상)
     */
    private void collectRingSubsets(List<String> rotation, Set<CanonicalSequence> ringSubsets) {
        int len = rotation.size();
        if (len <= MIN_SEQUENCE_LENGTH) {
            return;
        }

        // 고리: 두 번 이어 붙임
        List<String> doubled = new ArrayList<>(rotation);
        doubled.addAll(rotation);

        // 길이 2부터 len-1까지의 모든 연속 부분
        for (int subLen = MIN_SEQUENCE_LENGTH; subLen < len; subLen++) {
            for (int start = 0; start < len; start++) {
                List<String> sub = doubled.subList(start, start + subLen);
                CanonicalSequence subCanonical = CanonicalSequence.from(new ArrayList<>(sub));
                ringSubsets.add(subCanonical);
            }
        }
    }

    /**
     * 긴 묶음에서 나올 수 있는 모든 연속 부분(고리 포함)을 맵에 추가
     */
    private void addSubsetsToMap(List<String> rotation, int count,
                                  Map<CanonicalSequence, Integer> subsetCoverage) {
        int len = rotation.size();
        if (len <= MIN_SEQUENCE_LENGTH) {
            return;
        }

        List<String> doubled = new ArrayList<>(rotation);
        doubled.addAll(rotation);

        for (int subLen = MIN_SEQUENCE_LENGTH; subLen < len; subLen++) {
            for (int start = 0; start < len; start++) {
                List<String> sub = doubled.subList(start, start + subLen);
                CanonicalSequence subCanonical = CanonicalSequence.from(new ArrayList<>(sub));
                subsetCoverage.merge(subCanonical, count, Math::max);
            }
        }
    }

    // ========== 5. 결과 생성 ==========

    private List<SequenceCard> selectTop(
            Map<CanonicalSequence, SequenceResult> results,
            Map<CanonicalSequence, SequenceData> sequenceMap) {

        // 정렬: 횟수 내림차순 → 길이 내림차순 → 알파벳순
        List<Map.Entry<CanonicalSequence, SequenceResult>> sorted = new ArrayList<>(results.entrySet());
        sorted.sort((a, b) -> {
            int countCmp = Integer.compare(b.getValue().count, a.getValue().count);
            if (countCmp != 0) return countCmp;

            int lenCmp = Integer.compare(b.getKey().keys.size(), a.getKey().keys.size());
            if (lenCmp != 0) return lenCmp;

            // 알파벳순 (대표 회전 기준)
            List<String> aKeys = a.getValue().rotation;
            List<String> bKeys = b.getValue().rotation;
            for (int i = 0; i < aKeys.size(); i++) {
                int cmp = aKeys.get(i).compareTo(bKeys.get(i));
                if (cmp != 0) return cmp;
            }
            return 0;
        });

        List<SequenceCard> topResults = new ArrayList<>();

        for (int i = 0; i < Math.min(MAX_RESULTS, sorted.size()); i++) {
            var entry = sorted.get(i);
            CanonicalSequence canonical = entry.getKey();
            SequenceResult result = entry.getValue();
            SequenceData data = sequenceMap.get(canonical);

            // 대표 형태 (각 compareKey에서 가장 많이 나온 normalized)
            List<String> representativeForms = new ArrayList<>();
            for (String key : result.rotation) {
                String bestForm = data.getBestNormalizedForm(key);
                representativeForms.add(bestForm != null ? bestForm : key);
            }

            topResults.add(new SequenceCard(representativeForms, result.count));
        }

        return topResults;
    }

    // ========== 내부 클래스 ==========

    private record ProcessedCommand(
            String compareKey,
            String normalized,
            int sessionId,
            int position
    ) {}

    private record Occurrence(int sessionId, int startPosition) {}

    private record SequenceResult(List<String> rotation, int count) {}

    /**
     * 회전 정규화된 묶음 (사전순 최소 회전)
     */
    static class CanonicalSequence {
        final List<String> keys;

        private CanonicalSequence(List<String> keys) {
            this.keys = keys;
        }

        static CanonicalSequence from(List<String> keys) {
            List<String> minRotation = keys;
            for (int i = 1; i < keys.size(); i++) {
                List<String> rotated = rotate(keys, i);
                if (compare(rotated, minRotation) < 0) {
                    minRotation = rotated;
                }
            }
            return new CanonicalSequence(new ArrayList<>(minRotation));
        }

        private static List<String> rotate(List<String> list, int offset) {
            List<String> result = new ArrayList<>(list.size());
            for (int i = 0; i < list.size(); i++) {
                result.add(list.get((i + offset) % list.size()));
            }
            return result;
        }

        private static int compare(List<String> a, List<String> b) {
            for (int i = 0; i < a.size(); i++) {
                int cmp = a.get(i).compareTo(b.get(i));
                if (cmp != 0) return cmp;
            }
            return 0;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof CanonicalSequence that)) return false;
            return keys.equals(that.keys);
        }

        @Override
        public int hashCode() {
            return keys.hashCode();
        }
    }

    /**
     * 묶음의 출현 데이터
     */
    static class SequenceData {
        // 회전별 출현 위치
        Map<List<String>, List<Occurrence>> occurrencesByRotation = new HashMap<>();

        // compareKey -> normalized -> count
        Map<String, Map<String, Integer>> normalizedForms = new HashMap<>();

        void addOccurrence(List<String> rotation, int sessionId, int startPosition) {
            occurrencesByRotation
                    .computeIfAbsent(rotation, k -> new ArrayList<>())
                    .add(new Occurrence(sessionId, startPosition));
        }

        void addNormalizedForm(String compareKey, String normalized) {
            normalizedForms
                    .computeIfAbsent(compareKey, k -> new HashMap<>())
                    .merge(normalized, 1, Integer::sum);
        }

        int getTotalOccurrences() {
            int total = 0;
            for (List<Occurrence> occs : occurrencesByRotation.values()) {
                total += occs.size();
            }
            return total;
        }

        String getBestNormalizedForm(String compareKey) {
            Map<String, Integer> forms = normalizedForms.get(compareKey);
            if (forms == null || forms.isEmpty()) {
                return null;
            }
            return forms.entrySet().stream()
                    .max(Comparator.comparingInt(Map.Entry<String, Integer>::getValue)
                            .thenComparing(Map.Entry::getKey))
                    .map(Map.Entry::getKey)
                    .orElse(null);
        }
    }
}
