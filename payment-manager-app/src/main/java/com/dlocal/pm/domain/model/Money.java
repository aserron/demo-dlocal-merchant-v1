package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

public final class Money {
    private static final int SCALE = 2;
    private static final Money ZERO = new Money(BigDecimal.ZERO.setScale(SCALE, RoundingMode.HALF_UP));

    private final BigDecimal amount;

    private Money(BigDecimal amount) {
        this.amount = amount.setScale(SCALE, RoundingMode.HALF_UP);
    }

    public static Money zero() {
        return ZERO;
    }

    public static Money ofPositive(BigDecimal raw) {
        if (raw == null) {
            throw new InvalidRequestException("amount must be greater than zero");
        }
        BigDecimal rounded = raw.setScale(SCALE, RoundingMode.HALF_UP);
        if (rounded.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("amount must be greater than zero");
        }
        return new Money(rounded);
    }

    public static Money ofZeroOrPositive(BigDecimal raw) {
        if (raw == null) {
            return ZERO;
        }
        if (raw.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidRequestException("amount must not be negative");
        }
        return new Money(raw);
    }

    public BigDecimal amount() {
        return amount;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Money)) return false;
        Money money = (Money) o;
        return amount.compareTo(money.amount) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(amount.stripTrailingZeros());
    }

    @Override
    public String toString() {
        return amount.toPlainString();
    }
}
