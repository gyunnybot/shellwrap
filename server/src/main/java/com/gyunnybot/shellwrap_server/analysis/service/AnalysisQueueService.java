package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.AnalysisStatus;
import com.gyunnybot.shellwrap_server.analysis.domain.ResultData;
import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * 분석 대기열 처리 서비스.
 */
@Service
public class AnalysisQueueService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisQueueService.class);

    private final AnalysisRepository repository;
    private final AnalysisProcessor processor;
    private final AnalysisQueueService self;  // 프록시를 통한 내부 호출용
    private final int batchSize;
    private final int staleMinutes;
    private final boolean retainUploadData;

    public AnalysisQueueService(
            AnalysisRepository repository,
            AnalysisProcessor processor,
            @Lazy AnalysisQueueService self,
            @Value("${shellwrap.queue.batch-size:10}") int batchSize,
            @Value("${shellwrap.queue.stale-minutes:5}") int staleMinutes,
            @Value("${shellwrap.retain-upload-data:true}") boolean retainUploadData
    ) {
        this.repository = repository;
        this.processor = processor;
        this.self = self;
        this.batchSize = batchSize;
        this.staleMinutes = staleMinutes;
        this.retainUploadData = retainUploadData;
    }

    /**
     * 앱 시작 시 오래된 PROCESSING 상태를 PENDING으로 복구.
     */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void recoverStaleProcessing() {
        Instant threshold = Instant.now().minus(staleMinutes, ChronoUnit.MINUTES);
        List<Analysis> stale = repository.findStaleProcessing(AnalysisStatus.PROCESSING, threshold);

        if (!stale.isEmpty()) {
            log.info("{}분 이상 PROCESSING 상태인 {} 건을 PENDING으로 복구", staleMinutes, stale.size());
            for (Analysis analysis : stale) {
                analysis.resetToRetry();
            }
            repository.saveAll(stale);
        }
    }

    /**
     * 주기적으로 대기열에서 분석 작업을 가져와 처리.
     */
    @Scheduled(fixedDelayString = "${shellwrap.queue.poll-interval-ms:1000}")
    public void processQueue() {
        List<Analysis> pending = repository.findByStatusOrderByCreatedAtAsc(AnalysisStatus.PENDING);

        int processed = 0;
        for (Analysis analysis : pending) {
            if (processed >= batchSize) {
                break;
            }

            if (self.tryProcess(analysis.getId())) {
                processed++;
            }
        }
    }

    /**
     * 단일 분석 작업을 처리 시도.
     * 조건부 UPDATE로 선점에 성공한 경우에만 처리.
     *
     * @return 처리 성공 여부 (선점 실패 시 false)
     */
    @Transactional
    public boolean tryProcess(String id) {
        // 조건부 UPDATE로 선점 시도
        int updated = repository.claimForProcessing(id, Instant.now());
        if (updated == 0) {
            // 이미 다른 처리기가 가져감
            return false;
        }

        // 선점 성공, 분석 수행
        Analysis analysis = repository.findById(id).orElse(null);
        if (analysis == null) {
            return false;
        }

        try {
            ResultData result = processor.process(analysis);
            analysis.complete(result);

            if (!retainUploadData) {
                analysis.clearUploadData();
            }

            repository.save(analysis);
            log.debug("분석 완료: {}", id);
            return true;

        } catch (AnalysisException e) {
            handleFailure(analysis, e.getUserMessage());
            return true;

        } catch (Exception e) {
            // 내부 예외는 로그에만 남기고, 사용자에게는 일반 메시지
            log.error("분석 중 예외 발생: {}", id, e);
            handleFailure(analysis, "분석 중 오류가 발생했습니다");
            return true;
        }
    }

    private void handleFailure(Analysis analysis, String userMessage) {
        analysis.fail(userMessage);
        repository.save(analysis);

        if (analysis.getStatus() == AnalysisStatus.FAILED) {
            log.warn("분석 최종 실패 (3회 시도): {}", analysis.getId());
        } else {
            log.info("분석 실패, 재시도 예정: {} (시도 {}회)", analysis.getId(), analysis.getAttempts());
        }
    }
}
