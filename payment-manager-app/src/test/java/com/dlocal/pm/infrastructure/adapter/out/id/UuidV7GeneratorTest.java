package com.dlocal.pm.infrastructure.adapter.out.id;

import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.infrastructure.adapter.out.persistence.UuidBinaryConverter;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UuidV7GeneratorTest {

    @Test
    void generatesRfc9562Version7AndVariant2() {
        UuidV7Generator generator = new UuidV7Generator();
        UUID id = generator.nextId().value();

        assertEquals(7, id.version());
        assertEquals(2, id.variant());
    }

    @Test
    void generatesMonotonicOrderedIdsWithinSameMillisecond() {
        Clock fixed = Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC);
        UuidV7Generator generator = new UuidV7Generator(fixed, new SecureRandom());

        TransactionId first = generator.nextId();
        TransactionId second = generator.nextId();

        byte[] firstBytes = UuidBinaryConverter.toBytes(first.value());
        byte[] secondBytes = UuidBinaryConverter.toBytes(second.value());

        assertTrue(compareUnsigned(firstBytes, secondBytes) < 0,
                "Subsequent UUIDv7 binary representation should sort after previous");
    }

    @Test
    void roundTripsThroughBinary16Converter() {
        UUID original = new UuidV7Generator().nextId().value();
        byte[] bytes = UuidBinaryConverter.toBytes(original);
        assertEquals(16, bytes.length);
        assertEquals(original, UuidBinaryConverter.fromBytes(bytes));
    }

    private static int compareUnsigned(byte[] a, byte[] b) {
        for (int i = 0; i < Math.min(a.length, b.length); i++) {
            int cmp = Integer.compare(a[i] & 0xFF, b[i] & 0xFF);
            if (cmp != 0) {
                return cmp;
            }
        }
        return Integer.compare(a.length, b.length);
    }
}
