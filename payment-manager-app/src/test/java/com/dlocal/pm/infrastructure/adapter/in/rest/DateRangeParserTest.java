package com.dlocal.pm.infrastructure.adapter.in.rest;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import com.dlocal.pm.domain.model.DateRange;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DateRangeParserTest {

    @Test
    void parsesIsoDatesAsFullUtcDays() {
        DateRange range = DateRangeParser.parse("2026-06-01", "2026-06-01");
        assertEquals(Instant.parse("2026-06-01T00:00:00Z"), range.fromInclusive());
        assertEquals(Instant.parse("2026-06-02T00:00:00Z"), range.toExclusive());
    }

    @Test
    void parsesIsoInstants() {
        DateRange range = DateRangeParser.parse("2026-06-01T10:00:00Z", "2026-06-01T12:00:00Z");
        assertEquals(Instant.parse("2026-06-01T10:00:00Z"), range.fromInclusive());
        assertEquals(Instant.parse("2026-06-01T12:00:00.001Z"), range.toExclusive());
    }

    @Test
    void rejectsReversedOrMalformedDates() {
        assertThrows(InvalidRequestException.class, () -> DateRangeParser.parse("2026-06-10", "2026-06-01"));
        assertThrows(InvalidRequestException.class, () -> DateRangeParser.parse("not-a-date", "2026-06-01"));
    }
}
