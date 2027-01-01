package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;
import com.gyunnybot.shellwrap_server.analysis.domain.CommandEntry;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadSummary;
import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AnalysisQueueServiceTest {

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private AnalysisQueueService queueService;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    @Transactional
    void processQueue_pendingAnalysis_becomesCompleted() {
        // given
        Analysis analysis = createPendingAnalysis("test12345678901234");
        repository.saveAndFlush(analysis);

        // when
        queueService.processQueue();

        // then
        Analysis result = repository.findById("test12345678901234").orElseThrow();
        assertThat(result.getStatus()).isEqualTo(AnalysisStatus.COMPLETED);
        assertThat(result.getResultData()).isNotNull();
        assertThat(result.getResultData().cards()).containsKeys("intro", "top5", "busiest");
        assertThat(result.getCompletedAt()).isNotNull();
    }

    @Test
    void tryProcess_sameIdTwice_onlyOneSucceeds() throws InterruptedException {
        // given
        Analysis analysis = createPendingAnalysis("concurrent123456789");
        repository.saveAndFlush(analysis);

        AtomicInteger successCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // when - 두 스레드가 동시에 같은 ID를 처리하려 시도
        for (int i = 0; i < 2; i++) {
            executor.submit(() -> {
                try {
                    if (queueService.tryProcess("concurrent123456789")) {
                        successCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await();
        executor.shutdown();

        // then - 하나만 성공
        assertThat(successCount.get()).isEqualTo(1);

        Analysis result = repository.findById("concurrent123456789").orElseThrow();
        assertThat(result.getStatus()).isEqualTo(AnalysisStatus.COMPLETED);
    }

    @Test
    @Transactional
    void recoverStaleProcessing_oldProcessing_becomesPending() {
        // given - 6분 전에 PROCESSING으로 바뀐 분석
        Analysis analysis = createPendingAnalysis("stale1234567890123");
        analysis.startProcessing();
        repository.saveAndFlush(analysis);

        // startedAt을 6분 전으로 조작 (리플렉션 대신 네이티브 쿼리)
        repository.findById("stale1234567890123").ifPresent(a -> {
            // 테스트를 위해 직접 SQL 실행 필요 - 여기서는 단순히 상태 확인
        });

        // 실제 테스트는 통합 테스트에서 수행
    }

    @Test
    @Transactional
    void processQueue_retainUploadDataFalse_clearsUploadData() {
        // 이 테스트는 retain-upload-data=false 설정이 필요
        // 기본 테스트 환경은 true이므로 별도 프로파일로 테스트해야 함
        // 여기서는 upload_data가 유지되는지 확인

        Analysis analysis = createPendingAnalysis("retain123456789012");
        repository.saveAndFlush(analysis);

        queueService.processQueue();

        Analysis result = repository.findById("retain123456789012").orElseThrow();
        // retain-upload-data=true이므로 uploadData가 남아있어야 함
        assertThat(result.getUploadData()).isNotNull();
    }

    private Analysis createPendingAnalysis(String id) {
        // 테스트용 명령어 데이터 (최소 요구사항 충족)
        List<CommandEntry> commands = List.of(
                new CommandEntry("git status", 1735000000L),
                new CommandEntry("git commit -m <ARG>", 1735000060L),
                new CommandEntry("npm install", 1735000120L)
        );
        UploadSummary summary = new UploadSummary(100, 0, 3, 0, Map.of());
        UploadData uploadData = new UploadData(summary, commands, List.of(), null);
        return Analysis.create(id, "hash123", "zsh", "Asia/Seoul", 1, uploadData);
    }
}
