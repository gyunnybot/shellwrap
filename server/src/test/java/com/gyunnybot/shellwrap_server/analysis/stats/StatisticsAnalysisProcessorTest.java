package com.gyunnybot.shellwrap_server.analysis.stats;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadSummary;
import com.gyunnybot.shellwrap_server.analysis.service.AnalysisException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatisticsAnalysisProcessorTest {

    private final StatisticsAnalysisProcessor processor = new StatisticsAnalysisProcessor();

    // === 최소 줄 수 경계 테스트 ===

    @Test
    void process_99Lines_returnsInsufficientResult() throws AnalysisException {
        // 99줄 (최소 100줄 미만)
        Analysis analysis = createAnalysis(99);

        ResultData result = processor.process(analysis);

        // 모든 카드가 null이고 _insufficient 플래그가 true
        Map<String, Object> cards = result.cards();
        assertThat(cards.get("_insufficient")).isEqualTo(true);
        assertThat(cards.get("_totalLines")).isEqualTo(99);
        assertThat(cards.get("_minRequired")).isEqualTo(100);
        assertThat(cards.get("intro")).isNull();
        assertThat(cards.get("top5")).isNull();
    }

    @Test
    void process_100Lines_returnsValidResult() throws AnalysisException {
        // 100줄 (최소 조건 충족)
        Analysis analysis = createAnalysis(100);

        ResultData result = processor.process(analysis);

        // 카드가 계산됨 (_insufficient 플래그 없음)
        Map<String, Object> cards = result.cards();
        assertThat(cards.get("_insufficient")).isNull();
        assertThat(cards.get("intro")).isNotNull();
        assertThat(cards.get("top5")).isNotNull();
    }

    @Test
    void process_101Lines_returnsValidResult() throws AnalysisException {
        // 101줄 (최소 조건 초과)
        Analysis analysis = createAnalysis(101);

        ResultData result = processor.process(analysis);

        Map<String, Object> cards = result.cards();
        assertThat(cards.get("_insufficient")).isNull();
        assertThat(cards.get("intro")).isNotNull();
    }

    // === 유효하지 않은 입력 테스트 ===

    @Test
    void process_nullUploadData_throwsException() {
        Analysis analysis = Analysis.create("test12345678901234", "hash", "zsh", "Asia/Seoul", 1, null);

        assertThatThrownBy(() -> processor.process(analysis))
                .isInstanceOf(AnalysisException.class)
                .hasMessageContaining("업로드 데이터가 없습니다");
    }

    @Test
    void process_emptyCommands_throwsException() {
        UploadSummary summary = new UploadSummary(100, 0, 0, 0, Map.of());
        UploadData uploadData = new UploadData(summary, List.of(), List.of(), null);
        Analysis analysis = Analysis.create("test12345678901234", "hash", "zsh", "Asia/Seoul", 1, uploadData);

        assertThatThrownBy(() -> processor.process(analysis))
                .isInstanceOf(AnalysisException.class)
                .hasMessageContaining("명령어 데이터가 없습니다");
    }

    @Test
    void process_invalidTimezone_throwsException() {
        List<CommandEntry> commands = List.of(new CommandEntry("git status", null));
        UploadSummary summary = new UploadSummary(100, 0, 0, 0, Map.of());
        UploadData uploadData = new UploadData(summary, commands, List.of(), null);
        Analysis analysis = Analysis.create("test12345678901234", "hash", "zsh", "Invalid/Timezone", 1, uploadData);

        assertThatThrownBy(() -> processor.process(analysis))
                .isInstanceOf(AnalysisException.class)
                .hasMessageContaining("유효하지 않은 시간대");
    }

    // === 카드 계산 테스트 ===

    @Test
    void process_validData_calculatesAllCards() throws AnalysisException {
        Analysis analysis = createAnalysisWithTimestamps(150);

        ResultData result = processor.process(analysis);

        Map<String, Object> cards = result.cards();
        assertThat(cards.get("intro")).isNotNull();
        assertThat(cards.get("top5")).isNotNull();
        // busiest는 타임스탬프가 50개 이상이어야 함
        assertThat(cards.get("busiest")).isNotNull();
        // sequence는 6일차 구현 예정
        assertThat(cards.get("sequence")).isNull();
    }

    @Test
    void process_noTimestamps_busiestIsNull() throws AnalysisException {
        // 타임스탬프 없는 명령어
        Analysis analysis = createAnalysis(100);

        ResultData result = processor.process(analysis);

        Map<String, Object> cards = result.cards();
        // busiest 카드는 타임스탬프가 50개 이상 필요
        assertThat(cards.get("busiest")).isNull();
    }

    // === 헬퍼 메서드 ===

    private Analysis createAnalysis(int totalLines) {
        List<CommandEntry> commands = new ArrayList<>();
        for (int i = 0; i < Math.min(totalLines, 50); i++) {
            commands.add(new CommandEntry("git status", null));
        }
        for (int i = 50; i < Math.min(totalLines, 100); i++) {
            commands.add(new CommandEntry("npm install", null));
        }
        for (int i = 100; i < totalLines; i++) {
            commands.add(new CommandEntry("docker ps", null));
        }

        UploadSummary summary = new UploadSummary(totalLines, 0, 0, 0, Map.of());
        UploadData uploadData = new UploadData(summary, commands, List.of(), null);
        return Analysis.create("test12345678901234", "hash", "zsh", "Asia/Seoul", 1, uploadData);
    }

    private Analysis createAnalysisWithTimestamps(int totalLines) {
        List<CommandEntry> commands = new ArrayList<>();
        long baseTimestamp = 1735095600L; // 2024-12-25 12:00:00 KST

        for (int i = 0; i < totalLines; i++) {
            long timestamp = baseTimestamp + (i * 60); // 1분 간격
            commands.add(new CommandEntry("git status", timestamp));
        }

        UploadSummary summary = new UploadSummary(totalLines, 0, totalLines, 0, Map.of());
        UploadData uploadData = new UploadData(summary, commands, List.of(), null);
        return Analysis.create("test12345678901234", "hash", "zsh", "Asia/Seoul", 1, uploadData);
    }
}
