package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 분석 실패 시나리오 테스트.
 */
@SpringBootTest
class AnalysisQueueFailureTest {

    @TestConfiguration
    static class FailingProcessorConfig {
        @Bean
        @Primary
        public AnalysisProcessor failingProcessor() {
            return new FailingAnalysisProcessor();
        }
    }

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private AnalysisQueueService queueService;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void processQueue_threeFailures_becomesFailed() {
        // given
        Analysis analysis = createPendingAnalysis("fail3times12345678");
        repository.saveAndFlush(analysis);

        // when - 3번 처리 시도
        queueService.processQueue();  // 1회 실패, PENDING으로 복귀
        queueService.processQueue();  // 2회 실패, PENDING으로 복귀
        queueService.processQueue();  // 3회 실패, FAILED

        // then
        Analysis result = repository.findById("fail3times12345678").orElseThrow();
        assertThat(result.getStatus()).isEqualTo(AnalysisStatus.FAILED);
        assertThat(result.getAttempts()).isEqualTo(3);
        assertThat(result.getErrorMessage()).isEqualTo("분석 중 오류가 발생했습니다");
    }

    @Test
    void processQueue_twoFailures_stillPending() {
        // given
        Analysis analysis = createPendingAnalysis("fail2times12345678");
        repository.saveAndFlush(analysis);

        // when - 2번만 처리 시도
        queueService.processQueue();  // 1회 실패
        queueService.processQueue();  // 2회 실패

        // then - 아직 PENDING (재시도 가능)
        Analysis result = repository.findById("fail2times12345678").orElseThrow();
        assertThat(result.getStatus()).isEqualTo(AnalysisStatus.PENDING);
        assertThat(result.getAttempts()).isEqualTo(2);
    }

    private Analysis createPendingAnalysis(String id) {
        UploadData uploadData = new UploadData(null, List.of(), List.of(), null);
        return Analysis.create(id, "hash123", "zsh", "Asia/Seoul", 1, uploadData);
    }
}
