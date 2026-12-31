package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import java.time.Instant;
import java.util.Objects;

public final class DateRange {
    private final Instant fromInclusive;
    private final Instant toExclusive;

    private DateRange(Instant fromInclusive, Instant toExclusive) {
        this.fromInclusive = Objects.requireNonNull(fromInclusive, "from must not be null");
        this.toExclusive = Objects.requireNonNull(toExclusive, "to must not be null");
        if (!fromInclusive.isBefore(toExclusive)) {
            throw new InvalidRequestException("'from' must be before 'to'");
        }
    }

    public static DateRange of(Instant fromInclusive, Instant toExclusive) {
        return new DateRange(fromInclusive, toExclusive);
    }

    public Instant fromInclusive() {
        return fromInclusive;
    }

    public Instant toExclusive() {
        return toExclusive;
    }
}
