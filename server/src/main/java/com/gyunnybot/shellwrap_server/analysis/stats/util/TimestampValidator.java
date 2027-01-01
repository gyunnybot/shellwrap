package com.gyunnybot.shellwrap_server.analysis.stats.util;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * 타임스탬프 유효성 검사 유틸리티.
 * 유효하지 않은 시각: 지금보다 하루 이상 미래 또는 2000-01-01 이전
 */
public final class TimestampValidator {

    /**
     * 2000-01-01 00:00:00 UTC (Unix timestamp)
     */
    private static final long MIN_TIMESTAMP = 946684800L;

    private TimestampValidator() {
    }

    /**
     * 타임스탬프가 유효한지 확인한다.
     *
     * @param timestamp Unix timestamp (초 단위)
     * @return 유효하면 true
     */
    public static boolean isValid(Long timestamp) {
        if (timestamp == null) {
            return false;
        }

        // 2000-01-01 이전
        if (timestamp < MIN_TIMESTAMP) {
            return false;
        }

        // 지금보다 하루(24시간) 이상 미래
        long nowPlusOneDay = Instant.now().plus(1, ChronoUnit.DAYS).getEpochSecond();
        return timestamp <= nowPlusOneDay;
    }

    /**
     * 타임스탬프를 지정된 시간대의 LocalDate로 변환한다.
     *
     * @param timestamp Unix timestamp (초 단위)
     * @param zoneId    시간대
     * @return LocalDate, 유효하지 않으면 null
     */
    public static LocalDate toLocalDate(Long timestamp, ZoneId zoneId) {
        if (!isValid(timestamp)) {
            return null;
        }
        return Instant.ofEpochSecond(timestamp).atZone(zoneId).toLocalDate();
    }

    /**
     * 타임스탬프에서 요일(1=월요일, 7=일요일)을 구한다.
     *
     * @param timestamp Unix timestamp (초 단위)
     * @param zoneId    시간대
     * @return 요일 (1-7), 유효하지 않으면 -1
     */
    public static int getWeekday(Long timestamp, ZoneId zoneId) {
        if (!isValid(timestamp)) {
            return -1;
        }
        return Instant.ofEpochSecond(timestamp).atZone(zoneId).getDayOfWeek().getValue();
    }

    /**
     * 타임스탬프에서 시간(0-23)을 구한다.
     *
     * @param timestamp Unix timestamp (초 단위)
     * @param zoneId    시간대
     * @return 시간 (0-23), 유효하지 않으면 -1
     */
    public static int getHour(Long timestamp, ZoneId zoneId) {
        if (!isValid(timestamp)) {
            return -1;
        }
        return Instant.ofEpochSecond(timestamp).atZone(zoneId).getHour();
    }
}
