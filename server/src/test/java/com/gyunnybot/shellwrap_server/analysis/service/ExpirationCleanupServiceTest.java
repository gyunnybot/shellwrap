package com.gyunnybot.shellwrap_server.analysis.service;

import com.gyunnybot.shellwrap_server.analysis.domain.Analysis;
import com.gyunnybot.shellwrap_server.analysis.domain.UploadData;
import com.gyunnybot.shellwrap_server.analysis.repository.AnalysisRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 만료 데이터 자동 삭제 테스트.
 */
@SpringBootTest
class ExpirationCleanupServiceTest {

    @Autowired
    private AnalysisRepository repository;

    @Autowired
    private ExpirationCleanupService cleanupService;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
    }

    @Test
    void cleanupExpired_deletesOnlyExpiredRows() {
        // given - 만료된 항목 2개, 만료되지 않은 항목 2개
        Analysis expired1 = createAnalysisWithExpiry("expired1234567890", -1); // 1일 전 만료
        Analysis expired2 = createAnalysisWithExpiry("expired2345678901", -7); // 7일 전 만료
        Analysis active1 = createAnalysisWithExpiry("active12345678901", 1);   // 1일 후 만료
        Analysis active2 = createAnalysisWithExpiry("active23456789012", 7);   // 7일 후 만료

        repository.saveAll(List.of(expired1, expired2, active1, active2));
        repository.flush();

        assertThat(repository.count()).isEqualTo(4);

        // when
        cleanupService.cleanupExpired();

        // then - 만료된 항목만 삭제됨
        assertThat(repository.count()).isEqualTo(2);
        assertThat(repository.findById("expired1234567890")).isEmpty();
        assertThat(repository.findById("expired2345678901")).isEmpty();
        assertThat(repository.findById("active12345678901")).isPresent();
        assertThat(repository.findById("active23456789012")).isPresent();
    }

    @Test
    void cleanupExpired_noExpiredRows_deletesNothing() {
        // given - 모두 만료되지 않은 항목
        Analysis active1 = createAnalysisWithExpiry("active12345678901", 1);
        Analysis active2 = createAnalysisWithExpiry("active23456789012", 7);

        repository.saveAll(List.of(active1, active2));
        repository.flush();

        // when
        cleanupService.cleanupExpired();

        // then - 아무것도 삭제되지 않음
        assertThat(repository.count()).isEqualTo(2);
    }

    @Test
    void cleanupExpired_allExpired_deletesAll() {
        // given - 모두 만료된 항목
        Analysis expired1 = createAnalysisWithExpiry("expired1234567890", -1);
        Analysis expired2 = createAnalysisWithExpiry("expired2345678901", -7);

        repository.saveAll(List.of(expired1, expired2));
        repository.flush();

        // when
        cleanupService.cleanupExpired();

        // then - 모두 삭제됨
        assertThat(repository.count()).isEqualTo(0);
    }

    private Analysis createAnalysisWithExpiry(String id, int daysFromNow) {
        UploadData uploadData = new UploadData(null, List.of(), List.of(), null);
        Analysis analysis = Analysis.create(id, "hash123", "zsh", "Asia/Seoul", 1, uploadData);
        // expiresAt을 직접 설정 (ReflectionTestUtils 사용)
        Instant expiresAt = Instant.now().plus(daysFromNow, ChronoUnit.DAYS);
        ReflectionTestUtils.setField(analysis, "expiresAt", expiresAt);
        return analysis;
    }
}
