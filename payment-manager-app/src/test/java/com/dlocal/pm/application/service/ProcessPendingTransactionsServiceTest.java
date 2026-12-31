package com.dlocal.pm.application.service;

import com.dlocal.pm.domain.event.TransactionSettledEvent;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.model.StatusUpdate;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import com.dlocal.pm.domain.model.TransactionStatus;
import com.dlocal.pm.domain.port.out.DomainEventPublisher;
import com.dlocal.pm.domain.port.out.TransactionRepository;
import com.dlocal.pm.domain.service.SettlementPolicy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProcessPendingTransactionsServiceTest {

    @Mock
    private TransactionRepository repository;
    @Mock
    private DomainEventPublisher eventPublisher;

    @Test
    void doesNothingWhenNoPendingTransactionsExist() {
        when(repository.findAllPending()).thenReturn(Collections.emptyList());
        ProcessPendingTransactionsService service = new ProcessPendingTransactionsService(
                repository, new SettlementPolicy(() -> 0.5d), eventPublisher, Clock.systemUTC());

        assertEquals(0, service.processPending());
        verifyNoInteractions(eventPublisher);
    }

    @Test
    @SuppressWarnings("unchecked")
    void settlesPendingTransactionsAndPublishesEventsForUpdatedRowsOnly() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC);
        Transaction t1 = Transaction.createPending(
                TransactionId.of(UUID.fromString("01950000-0000-7000-8000-000000000001")),
                MerchantId.of("m1"), ExternalTransactionId.of("e1"),
                Money.ofPositive(new BigDecimal("10.00")), clock.instant());
        Transaction t2 = Transaction.createPending(
                TransactionId.of(UUID.fromString("01950000-0000-7000-8000-000000000002")),
                MerchantId.of("m1"), ExternalTransactionId.of("e2"),
                Money.ofPositive(new BigDecimal("20.00")), clock.instant());

        double[] samples = {0.2d, 0.85d};
        int[] idx = {0};
        SettlementPolicy policy = new SettlementPolicy(() -> samples[idx[0]++]);

        when(repository.findAllPending()).thenReturn(Arrays.asList(t1, t2));
        when(repository.updateStatusesIfPending(any(List.class))).thenReturn(new int[]{1, 1});

        ProcessPendingTransactionsService service = new ProcessPendingTransactionsService(
                repository, policy, eventPublisher, clock);

        int count = service.processPending();
        assertEquals(2, count);

        ArgumentCaptor<List<StatusUpdate>> captor = ArgumentCaptor.forClass(List.class);
        verify(repository).updateStatusesIfPending(captor.capture());
        assertEquals(TransactionStatus.PAID, captor.getValue().get(0).getNewStatus());
        assertEquals(TransactionStatus.REJECTED, captor.getValue().get(1).getNewStatus());
        verify(eventPublisher, times(2)).publish(any(TransactionSettledEvent.class));
    }
}
