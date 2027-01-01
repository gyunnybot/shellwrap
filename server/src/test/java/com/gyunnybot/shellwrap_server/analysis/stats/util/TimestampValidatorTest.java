package com.gyunnybot.shellwrap_server.analysis.stats.util;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class TimestampValidatorTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Test
    void isValid_null_returnsFalse() {
        assertThat(TimestampValidator.isValid(null)).isFalse();
    }

    @Test
    void isValid_validTimestamp_returnsTrue() {
        // 2024-12-25 12:00:00 UTC
        long timestamp = 1735128000L;
        assertThat(TimestampValidator.isValid(timestamp)).isTrue();
    }

    @Test
    void isValid_before2000_returnsFalse() {
        // 1999-12-31 23:59:59 UTC
        long timestamp = 946684799L;
        assertThat(TimestampValidator.isValid(timestamp)).isFalse();
    }

    @Test
    void isValid_exactly2000_returnsTrue() {
        // 2000-01-01 00:00:00 UTC
        long timestamp = 946684800L;
        assertThat(TimestampValidator.isValid(timestamp)).isTrue();
    }

    @Test
    void isValid_moreThanOneDayInFuture_returnsFalse() {
        // Current time + 2 days
        long futureTimestamp = Instant.now().getEpochSecond() + (2 * 24 * 60 * 60);
        assertThat(TimestampValidator.isValid(futureTimestamp)).isFalse();
    }

    @Test
    void isValid_lessThanOneDayInFuture_returnsTrue() {
        // Current time + 12 hours (within 1 day)
        long nearFuture = Instant.now().getEpochSecond() + (12 * 60 * 60);
        assertThat(TimestampValidator.isValid(nearFuture)).isTrue();
    }

    @Test
    void getWeekday_monday_returns1() {
        // 2024-12-23 is Monday
        // Find a Monday timestamp
        // 2024-12-23 00:00:00 KST = 2024-12-22 15:00:00 UTC
        long monday = 1734919200L;
        assertThat(TimestampValidator.getWeekday(monday, SEOUL)).isEqualTo(1);
    }

    @Test
    void getWeekday_sunday_returns7() {
        // Find a Sunday timestamp
        // 2024-12-22 is Sunday
        long sunday = 1734832800L; // 2024-12-22 00:00:00 KST
        assertThat(TimestampValidator.getWeekday(sunday, SEOUL)).isEqualTo(7);
    }

    @Test
    void getHour_midnight_returns0() {
        // 2024-12-25 00:00:00 KST
        long midnight = 1735052400L;
        assertThat(TimestampValidator.getHour(midnight, SEOUL)).isEqualTo(0);
    }

    @Test
    void getHour_noon_returns12() {
        // 2024-12-25 12:00:00 KST
        long noon = 1735095600L;
        assertThat(TimestampValidator.getHour(noon, SEOUL)).isEqualTo(12);
    }

    @Test
    void getHour_lateNight_returns23() {
        // 2024-12-25 23:00:00 KST
        long lateNight = 1735135200L;
        assertThat(TimestampValidator.getHour(lateNight, SEOUL)).isEqualTo(23);
    }

    @Test
    void toLocalDate_convertsToLocalDate() {
        // 2024-12-25 12:00:00 KST
        long timestamp = 1735095600L;
        assertThat(TimestampValidator.toLocalDate(timestamp, SEOUL).toString())
                .isEqualTo("2024-12-25");
    }

    @Test
    void toLocalDate_differentTimezone_convertsCorrectly() {
        // Same UTC timestamp, different timezone
        long timestamp = 1735128000L; // 2024-12-25 12:00:00 UTC

        ZoneId utc = ZoneId.of("UTC");
        ZoneId seoul = ZoneId.of("Asia/Seoul"); // UTC+9

        // UTC: 2024-12-25 12:00
        // KST: 2024-12-25 21:00
        assertThat(TimestampValidator.toLocalDate(timestamp, utc).toString())
                .isEqualTo("2024-12-25");
        assertThat(TimestampValidator.toLocalDate(timestamp, seoul).toString())
                .isEqualTo("2024-12-25");
    }

    // === 서머타임 경계 테스트 (America/New_York) ===

    @Test
    void getHour_dstSpringForward_skipsHour() {
        // 2024-03-10 02:00 EST → 03:00 EDT (spring forward)
        // 2024-03-10 01:59:59 EST = 2024-03-10 06:59:59 UTC = 1710053999
        // 2024-03-10 03:00:00 EDT = 2024-03-10 07:00:00 UTC = 1710054000
        ZoneId newYork = ZoneId.of("America/New_York");

        // 서머타임 전환 직전 (01:59 EST)
        long beforeDst = 1710053999L;
        assertThat(TimestampValidator.getHour(beforeDst, newYork)).isEqualTo(1);

        // 서머타임 전환 직후 (03:00 EDT)
        long afterDst = 1710054000L;
        assertThat(TimestampValidator.getHour(afterDst, newYork)).isEqualTo(3);
    }

    @Test
    void getHour_dstFallBack_repeatsHour() {
        // 2024-11-03 02:00 EDT → 01:00 EST (fall back)
        // 2024-11-03 01:30:00 EDT = 2024-11-03 05:30:00 UTC = 1730611800
        // 2024-11-03 01:30:00 EST = 2024-11-03 06:30:00 UTC = 1730615400
        ZoneId newYork = ZoneId.of("America/New_York");

        // 서머타임 종료 전 (01:30 EDT)
        long beforeFallBack = 1730611800L;
        assertThat(TimestampValidator.getHour(beforeFallBack, newYork)).isEqualTo(1);

        // 서머타임 종료 후 (01:30 EST - 같은 시간이지만 다른 UTC)
        long afterFallBack = 1730615400L;
        assertThat(TimestampValidator.getHour(afterFallBack, newYork)).isEqualTo(1);
    }

    @Test
    void getWeekday_dstTransition_correctDay() {
        // 서머타임 전환 시 날짜가 바뀌지 않아야 함
        ZoneId newYork = ZoneId.of("America/New_York");

        // 2024-03-10 (일요일) 서머타임 전환일
        long dstDay = 1710057600L; // 2024-03-10 03:00:00 EDT
        assertThat(TimestampValidator.getWeekday(dstDay, newYork)).isEqualTo(7); // 일요일
        assertThat(TimestampValidator.toLocalDate(dstDay, newYork).toString())
                .isEqualTo("2024-03-10");
    }

    @Test
    void toLocalDate_acrossDateLine_differentDates() {
        // 같은 UTC 시간이 시간대에 따라 다른 날짜가 될 수 있음
        // 2024-12-31 23:00:00 UTC = 1735686000
        long timestamp = 1735686000L;

        ZoneId utc = ZoneId.of("UTC");
        ZoneId seoul = ZoneId.of("Asia/Seoul"); // UTC+9
        ZoneId newYork = ZoneId.of("America/New_York"); // UTC-5

        // UTC: 2024-12-31 23:00 → 2024-12-31
        // KST: 2025-01-01 08:00 → 2025-01-01
        // EST: 2024-12-31 18:00 → 2024-12-31
        assertThat(TimestampValidator.toLocalDate(timestamp, utc).toString())
                .isEqualTo("2024-12-31");
        assertThat(TimestampValidator.toLocalDate(timestamp, seoul).toString())
                .isEqualTo("2025-01-01");
        assertThat(TimestampValidator.toLocalDate(timestamp, newYork).toString())
                .isEqualTo("2024-12-31");
    }

    // === 유효하지 않은 타임스탬프 테스트 ===

    @Test
    void getWeekday_invalidTimestamp_returnsNegative() {
        // 2000-01-01 이전
        assertThat(TimestampValidator.getWeekday(946684799L, SEOUL)).isEqualTo(-1);
        // null
        assertThat(TimestampValidator.getWeekday(null, SEOUL)).isEqualTo(-1);
    }

    @Test
    void getHour_invalidTimestamp_returnsNegative() {
        // 2000-01-01 이전
        assertThat(TimestampValidator.getHour(946684799L, SEOUL)).isEqualTo(-1);
        // null
        assertThat(TimestampValidator.getHour(null, SEOUL)).isEqualTo(-1);
    }

    @Test
    void toLocalDate_invalidTimestamp_returnsNull() {
        // 2000-01-01 이전
        assertThat(TimestampValidator.toLocalDate(946684799L, SEOUL)).isNull();
        // null
        assertThat(TimestampValidator.toLocalDate(null, SEOUL)).isNull();
    }
}
