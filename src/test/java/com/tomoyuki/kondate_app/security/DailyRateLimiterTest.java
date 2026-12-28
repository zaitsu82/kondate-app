package com.tomoyuki.kondate_app.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class DailyRateLimiterTest {

    /** テストで日付を進められるClock。 */
    private static class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @Test
    void 上限までは通って超過で止まる() {
        DailyRateLimiter limiter = new DailyRateLimiter(2);
        assertTrue(limiter.tryAcquire("192.0.2.1"));
        assertTrue(limiter.tryAcquire("192.0.2.1"));
        assertFalse(limiter.tryAcquire("192.0.2.1"));
    }

    @Test
    void IPごとに独立して数える() {
        DailyRateLimiter limiter = new DailyRateLimiter(1);
        assertTrue(limiter.tryAcquire("192.0.2.1"));
        assertFalse(limiter.tryAcquire("192.0.2.1"));
        assertTrue(limiter.tryAcquire("192.0.2.2"));
    }

    @Test
    void 翌日になるとリセットされる() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-28T12:00:00Z"));
        DailyRateLimiter limiter = new DailyRateLimiter(1, clock);
        assertTrue(limiter.tryAcquire("192.0.2.1"));
        assertFalse(limiter.tryAcquire("192.0.2.1"));

        clock.instant = Instant.parse("2026-12-29T00:00:01Z");
        assertTrue(limiter.tryAcquire("192.0.2.1"));
    }
}
