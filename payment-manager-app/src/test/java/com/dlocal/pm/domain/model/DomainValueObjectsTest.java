package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainValueObjectsTest {

    @Test
    void validatesMoneyRoundingAndPositivity() {
        assertEquals(new BigDecimal("10.56"), Money.ofPositive(new BigDecimal("10.555")).amount());
        assertThrows(InvalidRequestException.class, () -> Money.ofPositive(BigDecimal.ZERO));
        assertThrows(InvalidRequestException.class, () -> Money.ofPositive(new BigDecimal("-1")));
    }

    @Test
    void normalizesCurrencyCode() {
        CurrencyCode usd = CurrencyCode.of(" usd ");
        assertTrue(usd.isUsd());
        assertEquals("USD", usd.code());
        assertFalse(CurrencyCode.of("eur").isUsd());
        assertThrows(InvalidRequestException.class, () -> CurrencyCode.of("US"));
    }

    @Test
    void validatesDateRangeOrdering() {
        Instant t1 = Instant.parse("2026-01-01T00:00:00Z");
        Instant t2 = Instant.parse("2026-01-02T00:00:00Z");
        DateRange range = DateRange.of(t1, t2);
        assertEquals(t1, range.fromInclusive());
        assertThrows(InvalidRequestException.class, () -> DateRange.of(t2, t1));
        assertThrows(InvalidRequestException.class, () -> DateRange.of(t1, t1));
    }

    @Test
    void validatesIdentifiers() {
        assertThrows(InvalidRequestException.class, () -> MerchantId.of("  "));
        assertThrows(InvalidRequestException.class, () -> ExternalTransactionId.of(""));
        assertThrows(InvalidRequestException.class, () -> TransactionId.fromString("not-a-uuid"));
    }
}
