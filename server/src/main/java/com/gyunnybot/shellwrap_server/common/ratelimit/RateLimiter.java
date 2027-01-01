package com.gyunnybot.shellwrap_server.common.ratelimit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IP별 요청 제한 (분당 고정 윈도우).
 *
 * <p>각 IP에 대해 1분 윈도우 내 요청 수를 카운트한다.
 * 윈도우가 바뀌면 카운터가 리셋된다.</p>
 */
@Component
public class RateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);

    private final ConcurrentHashMap<String, WindowCounter> counters = new ConcurrentHashMap<>();
    private final int maxRequestsPerMinute;
    private final long cleanupThresholdMs;

    public RateLimiter(
            @Value("${shellwrap.ratelimit.requests-per-minute:60}") int maxRequestsPerMinute,
            @Value("${shellwrap.ratelimit.cleanup-minutes:10}") int cleanupMinutes
    ) {
        this.maxRequestsPerMinute = maxRequestsPerMinute;
        this.cleanupThresholdMs = cleanupMinutes * 60 * 1000L;
    }

    /**
     * 요청을 소비하려 시도한다.
     *
     * @param clientIp 클라이언트 IP
     * @return 허용되면 true, 제한 초과면 false
     */
    public boolean tryConsume(String clientIp) {
        WindowCounter counter = counters.computeIfAbsent(clientIp, k -> new WindowCounter());
        return counter.tryConsume(maxRequestsPerMinute);
    }

    /**
     * 오래 쓰이지 않은 버킷을 정리한다.
     */
    @Scheduled(fixedDelayString = "${shellwrap.ratelimit.cleanup-interval-ms:60000}")
    public void cleanup() {
        long threshold = System.currentTimeMillis() - cleanupThresholdMs;
        int removed = 0;

        var iterator = counters.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            if (entry.getValue().getLastAccessTime() < threshold) {
                iterator.remove();
                removed++;
            }
        }

        if (removed > 0) {
            log.debug("오래된 Rate Limit 버킷 {}개 정리, 남은 버킷: {}", removed, counters.size());
        }
    }

    /**
     * 현재 버킷 수를 반환한다 (테스트용).
     */
    int getBucketCount() {
        return counters.size();
    }

    /**
     * 모든 버킷을 초기화한다 (테스트용).
     */
    void clear() {
        counters.clear();
    }

    /**
     * 1분 윈도우 카운터.
     */
    private static class WindowCounter {
        private final AtomicLong windowMinute = new AtomicLong(0);
        private final AtomicInteger count = new AtomicInteger(0);
        private final AtomicLong lastAccessTime = new AtomicLong(System.currentTimeMillis());

        boolean tryConsume(int maxRequests) {
            long now = System.currentTimeMillis();
            long currentMinute = now / 60000;

            lastAccessTime.set(now);

            // 윈도우가 바뀌었으면 리셋
            long previousMinute = windowMinute.get();
            if (previousMinute != currentMinute) {
                // CAS로 윈도우 교체 시도
                if (windowMinute.compareAndSet(previousMinute, currentMinute)) {
                    count.set(1);
                    return true;
                }
                // 다른 스레드가 이미 교체함, 현재 윈도우 재확인
                if (windowMinute.get() == currentMinute) {
                    return count.incrementAndGet() <= maxRequests;
                }
            }

            // 같은 윈도우 내 카운트 증가
            return count.incrementAndGet() <= maxRequests;
        }

        long getLastAccessTime() {
            return lastAccessTime.get();
        }
    }
}
