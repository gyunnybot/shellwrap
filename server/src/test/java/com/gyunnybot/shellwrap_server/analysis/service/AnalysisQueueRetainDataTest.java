package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadSummary;
import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * retain-upload-data=false일 때 upload_data가 삭제되는지 테스트.
 */
@SpringBootTest
@TestPropertySource(properties = "shellwrap.retain-upload-data=false")
class AnalysisQueueRetainDataTest {

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private AnalysisQueueService queueService;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void processQueue_retainFalse_clearsUploadData() {
        // given
        UploadSummary summary = new UploadSummary(100, 0, 0, 0, Map.of());
        List<CommandEntry> commands = List.of(new CommandEntry("git status", null));
        UploadData uploadData = new UploadData(summary, commands, List.of(), null);

        Analysis analysis = Analysis.create(
                "cleardata1234567890",
                "hash123",
                "zsh",
                "Asia/Seoul",
                1,
                uploadData
        );
        repository.saveAndFlush(analysis);

        // uploadData가 저장되었는지 확인
        Analysis saved = repository.findById("cleardata1234567890").orElseThrow();
        assertThat(saved.getUploadData()).isNotNull();

        // when
        queueService.processQueue();

        // then
        Analysis result = repository.findById("cleardata1234567890").orElseThrow();
        assertThat(result.getStatus()).isEqualTo(AnalysisStatus.COMPLETED);
        assertThat(result.getUploadData()).isNull();  // 삭제됨
        assertThat(result.getResultData()).isNotNull();  // 결과는 있음
    }
}
