package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import java.util.Objects;

public final class ExternalTransactionId {
    public static final int MAX_LENGTH = 128;
    private final String value;

    private ExternalTransactionId(String value) {
        this.value = value;
    }

    public static ExternalTransactionId of(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidRequestException("transaction_id must not be blank");
        }
        String normalized = raw.trim();
        if (normalized.length() > MAX_LENGTH) {
            throw new InvalidRequestException("transaction_id exceeds max length of " + MAX_LENGTH);
        }
        return new ExternalTransactionId(normalized);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ExternalTransactionId)) return false;
        ExternalTransactionId that = (ExternalTransactionId) o;
        return value.equals(that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
