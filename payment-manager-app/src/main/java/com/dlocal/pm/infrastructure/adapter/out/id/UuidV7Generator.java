package com.dlocal.pm.infrastructure.adapter.out.id;

import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.port.out.IdGenerator;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.Objects;
import java.util.UUID;

/**
 * Thread-safe RFC 9562 UUIDv7 generator for Java 8.
 * Layout: 48-bit Unix epoch ms | 4-bit version (7) | 12-bit monotonic seq | 2-bit variant (10) | 62-bit random.
 */
public class UuidV7Generator implements IdGenerator {
    private static final int MAX_SEQ = 0x0FFF;

    private final Clock clock;
    private final SecureRandom random;

    private long lastTimestampMs = -1L;
    private int sequence = 0;

    public UuidV7Generator() {
        this(Clock.systemUTC(), new SecureRandom());
    }

    public UuidV7Generator(Clock clock, SecureRandom random) {
        this.clock = Objects.requireNonNull(clock, "clock is required");
        this.random = Objects.requireNonNull(random, "random is required");
    }

    @Override
    public synchronized TransactionId nextId() {
        long nowMs = clock.millis();
        if (nowMs > lastTimestampMs) {
            lastTimestampMs = nowMs;
            sequence = random.nextInt(0x0400);
        } else {
            sequence = (sequence + 1) & MAX_SEQ;
            if (sequence == 0) {
                lastTimestampMs++;
            }
        }

        long msb = (lastTimestampMs << 16) | 0x7000L | (sequence & MAX_SEQ);
        long lsb = (random.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return TransactionId.of(new UUID(msb, lsb));
    }
}
