package com.gyunnybot.shellwrap_server.common.ratelimit;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * RateLimiter 단위 테스트.
 */
class RateLimiterTest {

    @Test
    void tryConsume_withinLimit_returnsTrue() {
        // given
        RateLimiter limiter = new RateLimiter(60, 10);

        // when & then
        for (int i = 0; i < 60; i++) {
            assertThat(limiter.tryConsume("192.168.1.1")).isTrue();
        }
    }

    @Test
    void tryConsume_exceedsLimit_returnsFalse() {
        // given
        RateLimiter limiter = new RateLimiter(5, 10);

        // 5회 성공
        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryConsume("192.168.1.1")).isTrue();
        }

        // when - 6번째
        boolean result = limiter.tryConsume("192.168.1.1");

        // then
        assertThat(result).isFalse();
    }

    @Test
    void tryConsume_differentIps_independentLimits() {
        // given
        RateLimiter limiter = new RateLimiter(2, 10);

        // IP A가 제한에 도달
        limiter.tryConsume("192.168.1.1");
        limiter.tryConsume("192.168.1.1");
        assertThat(limiter.tryConsume("192.168.1.1")).isFalse();

        // when - IP B
        boolean result = limiter.tryConsume("192.168.1.2");

        // then - IP B는 영향 없음
        assertThat(result).isTrue();
    }

    @Test
    void cleanup_removesStaleEntries() throws InterruptedException {
        // given - cleanup 기준 1분(60초), 하지만 테스트에서는 밀리초 단위로 동작
        // cleanupMinutes=0으로 설정하면 즉시 stale 처리됨 (threshold = now - 0)
        // 하지만 이건 테스트하기 어려우므로, lastAccessTime을 직접 조작하거나
        // 짧은 시간으로 테스트

        // cleanup 기준을 매우 짧게 설정 (0분 = 즉시 정리 대상)
        // 실제로는 System.currentTimeMillis() 기반이라 테스트가 어려움
        // 대신 버킷이 생성되고 cleanup 호출 시 정리되는지 확인

        RateLimiter limiter = new RateLimiter(60, 0);  // 0분 = 즉시 stale

        limiter.tryConsume("192.168.1.1");
        limiter.tryConsume("192.168.1.2");
        assertThat(limiter.getBucketCount()).isEqualTo(2);

        // 약간의 시간 경과 (cleanup threshold가 now - 0ms이므로 과거 시간은 모두 stale)
        Thread.sleep(10);

        // when
        limiter.cleanup();

        // then - 0분 threshold이므로 모두 정리됨
        assertThat(limiter.getBucketCount()).isEqualTo(0);
    }

    @Test
    void cleanup_keepsRecentEntries() {
        // given - 10분 cleanup threshold
        RateLimiter limiter = new RateLimiter(60, 10);

        limiter.tryConsume("192.168.1.1");
        limiter.tryConsume("192.168.1.2");
        assertThat(limiter.getBucketCount()).isEqualTo(2);

        // when - 바로 cleanup (아직 10분 안 지남)
        limiter.cleanup();

        // then - 최근 항목이므로 유지됨
        assertThat(limiter.getBucketCount()).isEqualTo(2);
    }
}
