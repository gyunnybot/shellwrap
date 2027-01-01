package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * 만료된 분석 결과를 주기적으로 삭제한다.
 */
@Service
public class ExpirationCleanupService {

    private static final Logger log = LoggerFactory.getLogger(ExpirationCleanupService.class);

    private final AnalysisRepository repository;

    public ExpirationCleanupService(AnalysisRepository repository) {
        this.repository = repository;
    }

    /**
     * 만료된 분석 결과를 삭제한다.
     * 기본 1시간마다 실행.
     */
    @Scheduled(fixedDelayString = "${shellwrap.cleanup.interval-ms:3600000}")
    @Transactional
    public void cleanupExpired() {
        int deleted = repository.deleteExpired(Instant.now());
        if (deleted > 0) {
            log.info("만료된 분석 결과 {}건 삭제", deleted);
        }
    }
}
