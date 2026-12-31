package com.dlocal.pm.application.service;

import com.dlocal.pm.application.port.in.CreateSaleUseCase.CreateSaleCommand;
import com.dlocal.pm.domain.event.SaleCreatedEvent;
import com.dlocal.pm.domain.exception.DuplicateTransactionException;
import com.dlocal.pm.domain.exception.MerchantNotFoundException;
import com.dlocal.pm.domain.model.CurrencyCode;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.port.out.DomainEventPublisher;
import com.dlocal.pm.domain.port.out.ExchangeRatePort;
import com.dlocal.pm.domain.port.out.IdGenerator;
import com.dlocal.pm.domain.port.out.MerchantVerificationPort;
import com.dlocal.pm.domain.port.out.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateSaleServiceTest {

    @Mock
    private MerchantVerificationPort merchantPort;
    @Mock
    private TransactionRepository repository;
    @Mock
    private ExchangeRatePort exchangeRatePort;
    @Mock
    private IdGenerator idGenerator;
    @Mock
    private DomainEventPublisher eventPublisher;

    private CreateSaleService service;
    private Clock fixedClock;

    @BeforeEach
    void setUp() {
        fixedClock = Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC);
        service = new CreateSaleService(merchantPort, repository, exchangeRatePort, idGenerator, eventPublisher, fixedClock);
    }

    @Test
    void createsPendingSaleInUsdAndPublishesEvent() {
        TransactionId generatedId = TransactionId.of(UUID.fromString("01950000-0000-7000-8000-000000000001"));
        when(merchantPort.exists(MerchantId.of("merchant-1"))).thenReturn(true);
        when(repository.findByMerchantAndExternalId(MerchantId.of("merchant-1"), ExternalTransactionId.of("tx-1")))
                .thenReturn(Optional.empty());
        when(exchangeRatePort.convertToUsd(CurrencyCode.of("EUR"), Money.ofPositive(new BigDecimal("100"))))
                .thenReturn(Money.ofPositive(new BigDecimal("110.00")));
        when(idGenerator.nextId()).thenReturn(generatedId);

        TransactionId result = service.createSale(
                new CreateSaleCommand("EUR", new BigDecimal("100"), "tx-1", "merchant-1"));

        assertEquals(generatedId, result);
        verify(repository).insert(any(Transaction.class));
        verify(eventPublisher).publish(any(SaleCreatedEvent.class));
    }

    @Test
    void returnsExistingIdWithoutCallingFxOnDuplicate() {
        TransactionId existingId = TransactionId.of(UUID.fromString("01950000-0000-7000-8000-000000000099"));
        Transaction existing = Transaction.createPending(
                existingId, MerchantId.of("merchant-1"), ExternalTransactionId.of("tx-dup"),
                Money.ofPositive(new BigDecimal("50.00")), fixedClock.instant());

        when(merchantPort.exists(MerchantId.of("merchant-1"))).thenReturn(true);
        when(repository.findByMerchantAndExternalId(MerchantId.of("merchant-1"), ExternalTransactionId.of("tx-dup")))
                .thenReturn(Optional.of(existing));

        TransactionId result = service.createSale(
                new CreateSaleCommand("EUR", new BigDecimal("50"), "tx-dup", "merchant-1"));

        assertEquals(existingId, result);
        verifyNoInteractions(exchangeRatePort, idGenerator, eventPublisher);
    }

    @Test
    void handlesConcurrentDuplicateInsertRace() {
        TransactionId raceWinnerId = TransactionId.of(UUID.fromString("01950000-0000-7000-8000-000000000077"));
        Transaction raceWinner = Transaction.createPending(
                raceWinnerId, MerchantId.of("merchant-1"), ExternalTransactionId.of("tx-race"),
                Money.ofPositive(new BigDecimal("25.00")), fixedClock.instant());

        when(merchantPort.exists(MerchantId.of("merchant-1"))).thenReturn(true);
        when(repository.findByMerchantAndExternalId(MerchantId.of("merchant-1"), ExternalTransactionId.of("tx-race")))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(raceWinner));
        when(exchangeRatePort.convertToUsd(CurrencyCode.of("USD"), Money.ofPositive(new BigDecimal("25"))))
                .thenReturn(Money.ofPositive(new BigDecimal("25.00")));
        when(idGenerator.nextId()).thenReturn(TransactionId.of(UUID.fromString("01950000-0000-7000-8000-000000000078")));
        when(repository.insert(any(Transaction.class))).thenThrow(new DuplicateTransactionException("dup", null));

        TransactionId result = service.createSale(
                new CreateSaleCommand("USD", new BigDecimal("25"), "tx-race", "merchant-1"));

        assertEquals(raceWinnerId, result);
    }

    @Test
    void throwsMerchantNotFoundWhenCheckReturnsFalse() {
        when(merchantPort.exists(MerchantId.of("unknown"))).thenReturn(false);

        assertThrows(MerchantNotFoundException.class, () ->
                service.createSale(new CreateSaleCommand("USD", new BigDecimal("10"), "tx-1", "unknown")));
        verifyNoInteractions(repository, exchangeRatePort);
    }
}
