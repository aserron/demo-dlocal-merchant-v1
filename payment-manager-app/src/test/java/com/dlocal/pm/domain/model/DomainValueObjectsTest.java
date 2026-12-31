package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DomainValueObjectsTest {

    @Test
    void currencyCodeNormalizesAndValidates() {
        assertEquals(CurrencyCode.USD, CurrencyCode.of(" usd "));
        assertEquals("EUR", CurrencyCode.of("eur").getValue());
        assertThrows(InvalidRequestException.class, () -> CurrencyCode.of(null));
        assertThrows(InvalidRequestException.class, () -> CurrencyCode.of("US"));
        assertThrows(InvalidRequestException.class, () -> CurrencyCode.of("US1"));
    }

    @Test
    void moneyScalesAndValidatesPositiveAmounts() {
        Money usd = Money.positiveUsd(new BigDecimal("10.555"));
        assertEquals(new BigDecimal("10.56"), usd.getAmount());
        assertEquals(CurrencyCode.USD, usd.getCurrency());

        assertThrows(InvalidRequestException.class, () -> Money.positiveUsd(BigDecimal.ZERO));
        assertThrows(InvalidRequestException.class, () -> Money.positiveUsd(new BigDecimal("-1.00")));
        assertThrows(InvalidRequestException.class, () -> Money.usd(new BigDecimal("-0.01")));
    }

    @Test
    void merchantAndExternalIdsRejectBlankAndOversized() {
        assertEquals("merchant-1", MerchantId.of("  merchant-1 ").getValue());
        assertThrows(InvalidRequestException.class, () -> MerchantId.of("   "));
        assertThrows(InvalidRequestException.class, () -> MerchantId.of(repeat('a', 65)));

        assertEquals("tx-001", ExternalTransactionId.of(" tx-001 ").getValue());
        assertThrows(InvalidRequestException.class, () -> ExternalTransactionId.of(""));
        assertThrows(InvalidRequestException.class, () -> ExternalTransactionId.of(repeat('b', 129)));
    }

    @Test
    void transactionIdParsesValidUuidAndRejectsInvalid() {
        UUID raw = UUID.randomUUID();
        assertEquals(raw, TransactionId.parse(raw.toString()).getValue());
        assertThrows(InvalidRequestException.class, () -> TransactionId.parse("not-a-uuid"));
        assertThrows(InvalidRequestException.class, () -> TransactionId.parse(""));
    }

    @Test
    void dateRangeValidatesBoundsAndContainment() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        Instant mid = Instant.parse("2026-01-01T12:00:00Z");
        Instant end = Instant.parse("2026-01-02T00:00:00Z");

        DateRange range = DateRange.of(start, end);
        assertTrue(range.contains(start));
        assertTrue(range.contains(mid));
        assertTrue(range.contains(end));
        assertFalse(range.contains(end.plusSeconds(1)));

        assertThrows(InvalidRequestException.class, () -> DateRange.of(end, start));
    }

    @Test
    void transactionEnforcesPendingCreationAndSingleSettlement() {
        Transaction tx = Transaction.createPending(
                TransactionId.of(UUID.randomUUID()),
                MerchantId.of("merchant-1"),
                ExternalTransactionId.of("tx-1"),
                Money.positiveUsd(new BigDecimal("25.00")),
                Instant.parse("2026-01-01T00:00:00Z")
        );
        assertEquals(TransactionStatus.PENDING, tx.getStatus());

        Transaction settled = tx.settle(TransactionStatus.PAID);
        assertEquals(TransactionStatus.PAID, settled.getStatus());
        assertThrows(InvalidRequestException.class, () -> tx.settle(TransactionStatus.PENDING));
        assertThrows(IllegalStateException.class, () -> settled.settle(TransactionStatus.REJECTED));
    }

    private static String repeat(char c, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }
}
