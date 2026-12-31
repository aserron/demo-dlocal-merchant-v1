package com.dlocal.pm.infrastructure.adapter.in.rest;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import com.dlocal.pm.domain.model.DateRange;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;

public final class DateRangeParser {
    private DateRangeParser() {
    }

    public static DateRange parse(String rawFrom, String rawTo) {
        Instant from = parseBoundary(rawFrom, "from", true);
        Instant to = parseBoundary(rawTo, "to", false);
        return DateRange.of(from, to);
    }

    private static Instant parseBoundary(String raw, String paramName, boolean isFrom) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new InvalidRequestException(paramName + " must not be blank");
        }
        String trimmed = raw.trim();
        try {
            if (trimmed.length() == 10) {
                LocalDate date = LocalDate.parse(trimmed);
                return (isFrom ? date : date.plusDays(1)).atStartOfDay(ZoneOffset.UTC).toInstant();
            }
            if (trimmed.endsWith("Z")) {
                Instant instant = Instant.parse(trimmed);
                return isFrom ? instant : instant.plusMillis(1);
            }
            Instant instant = LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC);
            return isFrom ? instant : instant.plusMillis(1);
        } catch (DateTimeParseException ex) {
            throw new InvalidRequestException("Invalid date format for '" + paramName + "': " + trimmed, ex);
        }
    }
}
