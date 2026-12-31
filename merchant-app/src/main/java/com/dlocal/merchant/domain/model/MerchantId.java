package com.dlocal.merchant.domain.model;

import com.dlocal.merchant.domain.exception.InvalidMerchantIdException;
import java.util.Objects;

public final class MerchantId {
    public static final int MAX_LENGTH = 64;

    private final String value;

    private MerchantId(String value) {
        this.value = value;
    }

    public static MerchantId of(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidMerchantIdException("merchant_id must not be blank");
        }
        String normalized = raw.trim();
        if (normalized.length() > MAX_LENGTH) {
            throw new InvalidMerchantIdException("merchant_id exceeds maximum length of " + MAX_LENGTH);
        }
        return new MerchantId(normalized);
    }

    public String value() {
        return value;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof MerchantId)) return false;
        MerchantId that = (MerchantId) o;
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
