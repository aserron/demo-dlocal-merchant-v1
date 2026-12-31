package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import java.util.Objects;
import java.util.UUID;

public final class TransactionId {
    private final UUID value;

    private TransactionId(UUID value) {
        this.value = Objects.requireNonNull(value, "transaction id must not be null");
    }

    public static TransactionId of(UUID uuid) {
        return new TransactionId(uuid);
    }

    public static TransactionId fromString(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidRequestException("id must not be blank");
        }
        try {
            return new TransactionId(UUID.fromString(raw.trim()));
        } catch (IllegalArgumentException ex) {
            throw new InvalidRequestException("id must be a valid UUID", ex);
        }
    }

    public UUID value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TransactionId)) return false;
        TransactionId that = (TransactionId) o;
        return value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return value.hashCode();
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
