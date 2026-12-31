package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import java.util.Locale;
import java.util.Objects;

public final class CurrencyCode {
    private static final String USD_CODE = "USD";
    private final String code;

    private CurrencyCode(String code) {
        this.code = code;
    }

    public static CurrencyCode of(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidRequestException("currency must not be blank");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!normalized.matches("[A-Z]{3}")) {
            throw new InvalidRequestException("currency must be a 3-letter ISO code");
        }
        return new CurrencyCode(normalized);
    }

    public String code() {
        return code;
    }

    public boolean isUsd() {
        return USD_CODE.equals(code);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof CurrencyCode)) return false;
        CurrencyCode that = (CurrencyCode) o;
        return code.equals(that.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }

    @Override
    public String toString() {
        return code;
    }
}
