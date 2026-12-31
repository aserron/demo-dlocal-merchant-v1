package com.dlocal.pm.infrastructure.adapter.out.id;

import com.dlocal.pm.infrastructure.adapter.out.persistence.UuidBinaryConverter;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UuidV7GeneratorTest {

    @Test
    void generatesRfc9562Version7AndVariant2() {
        Instant fixed = Instant.ofEpochMilli(1735689600123L);
        Clock fixedClock = Clock.fixed(fixed, ZoneOffset.UTC);
        UuidV7Generator generator = new UuidV7Generator(fixedClock, new SecureRandom());

        UUID uuid = generator.generateUuid();

        assertEquals(7, uuid.version());
        assertEquals(2, uuid.variant());
        assertEquals(1735689600123L, uuid.getMostSignificantBits() >>> 16);
    }

    @Test
    void generatesMonotonicUniqueIdsWithinSameMillisecond() {
        Instant fixed = Instant.ofEpochMilli(1735689600000L);
        Clock fixedClock = Clock.fixed(fixed, ZoneOffset.UTC);
        UuidV7Generator generator = new UuidV7Generator(fixedClock, new SecureRandom());

        int count = 500;
        UUID[] ids = new UUID[count];
        Set<UUID> unique = new HashSet<>();

        for (int i = 0; i < count; i++) {
            UUID id = generator.generateUuid();
            ids[i] = id;
            unique.add(id);
            if (i > 0) {
                assertTrue(
                        ids[i].compareTo(ids[i - 1]) > 0,
                        "Expected UUIDv7 sequence to be strictly increasing within the same millisecond"
                );
            }
        }
        assertEquals(count, unique.size());
    }

    @Test
    void binaryRoundTripPreservesOrderAndValue() {
        UuidV7Generator generator = new UuidV7Generator();
        UUID first = generator.generateUuid();
        UUID second = generator.generateUuid();

        byte[] firstBytes = UuidBinaryConverter.toBytes(first);
        byte[] secondBytes = UuidBinaryConverter.toBytes(second);

        assertEquals(16, firstBytes.length);
        assertEquals(16, secondBytes.length);
        assertEquals(first, UuidBinaryConverter.fromBytes(firstBytes));
        assertEquals(second, UuidBinaryConverter.fromBytes(secondBytes));
        assertArrayEquals(firstBytes, UuidBinaryConverter.toBytes(UuidBinaryConverter.fromBytes(firstBytes)));
        assertTrue(compareUnsigned(firstBytes, secondBytes) < 0,
                "Big-endian BINARY(16) bytes should preserve UUIDv7 chronological order: "
                        + Arrays.toString(firstBytes) + " vs " + Arrays.toString(secondBytes));
    }

    private int compareUnsigned(byte[] a, byte[] b) {
        for (int i = 0; i < a.length; i++) {
            int diff = (a[i] & 0xFF) - (b[i] & 0xFF);
            if (diff != 0) {
                return diff;
            }
        }
        return 0;
    }
}
