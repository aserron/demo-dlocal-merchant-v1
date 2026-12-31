package com.dlocal.pm.infrastructure.adapter.out.persistence;

import java.nio.ByteBuffer;
import java.util.Objects;
import java.util.UUID;

/**
 * Converts between java.util.UUID and big-endian 16-byte array for MySQL 5.7 BINARY(16) storage.
 */
public final class UuidBinaryConverter {
    private static final int UUID_BYTE_LENGTH = 16;

    private UuidBinaryConverter() {
    }

    public static byte[] toBytes(UUID uuid) {
        Objects.requireNonNull(uuid, "uuid must not be null");
        ByteBuffer buffer = ByteBuffer.allocate(UUID_BYTE_LENGTH);
        buffer.putLong(uuid.getMostSignificantBits());
        buffer.putLong(uuid.getLeastSignificantBits());
        return buffer.array();
    }

    public static UUID fromBytes(byte[] bytes) {
        if (bytes == null || bytes.length != UUID_BYTE_LENGTH) {
            throw new IllegalArgumentException("Expected 16 bytes for UUID conversion");
        }
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        long msb = buffer.getLong();
        long lsb = buffer.getLong();
        return new UUID(msb, lsb);
    }
}
