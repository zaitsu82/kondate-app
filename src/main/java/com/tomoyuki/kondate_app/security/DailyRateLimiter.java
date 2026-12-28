package com.tomoyuki.kondate_app.security;

import java.time.Clock;
import java.time.LocalDate;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * IP単位・1日あたりの回数制限。インメモリ保持で、再起動でリセットされる
 * （ステートレスMVPの割り切り。複数インスタンス構成になったら外部ストアへ移す）。
 */
public class DailyRateLimiter {

    private record Counter(LocalDate date, AtomicInteger count) {
    }

    private final int dailyLimit;
    private final Clock clock;
    private final ConcurrentHashMap<String, Counter> counters = new ConcurrentHashMap<>();

    public DailyRateLimiter(int dailyLimit) {
        this(dailyLimit, Clock.systemDefaultZone());
    }

    DailyRateLimiter(int dailyLimit, Clock clock) {
        this.dailyLimit = dailyLimit;
        this.clock = clock;
    }

    /** 上限内なら1回分を消費して true、超過なら消費せず false。 */
    public boolean tryAcquire(String key) {
        LocalDate today = LocalDate.now(clock);
        Counter counter = counters.compute(key, (k, existing) ->
                existing == null || !existing.date().equals(today)
                        ? new Counter(today, new AtomicInteger())
                        : existing);
        return counter.count().incrementAndGet() <= dailyLimit;
    }
}
