package com.dlocal.pm.application.service;

import com.dlocal.pm.application.port.in.ProcessPendingTransactionsUseCase;
import com.dlocal.pm.domain.event.TransactionSettledEvent;
import com.dlocal.pm.domain.model.StatusUpdate;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionStatus;
import com.dlocal.pm.domain.port.out.DomainEventPublisher;
import com.dlocal.pm.domain.port.out.TransactionRepository;
import com.dlocal.pm.domain.service.SettlementPolicy;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ProcessPendingTransactionsService implements ProcessPendingTransactionsUseCase {
    private final TransactionRepository transactionRepository;
    private final SettlementPolicy settlementPolicy;
    private final DomainEventPublisher eventPublisher;
    private final Clock clock;

    public ProcessPendingTransactionsService(TransactionRepository transactionRepository,
                                             SettlementPolicy settlementPolicy,
                                             DomainEventPublisher eventPublisher,
                                             Clock clock) {
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
        this.settlementPolicy = Objects.requireNonNull(settlementPolicy);
        this.eventPublisher = Objects.requireNonNull(eventPublisher);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public int processPending() {
        List<Transaction> pending = transactionRepository.findAllPending();
        if (pending.isEmpty()) {
            return 0;
        }

        List<StatusUpdate> updates = new ArrayList<>(pending.size());
        for (Transaction tx : pending) {
            TransactionStatus nextStatus = settlementPolicy.decideOutcome();
            updates.add(new StatusUpdate(tx.getId(), nextStatus));
        }

        int[] results = transactionRepository.updateStatusesIfPending(updates);
        Instant now = clock.instant();
        int updatedCount = 0;
        for (int i = 0; i < results.length; i++) {
            if (results[i] > 0) {
                updatedCount++;
                StatusUpdate update = updates.get(i);
                eventPublisher.publish(new TransactionSettledEvent(update.getId(), update.getNewStatus(), now));
            }
        }
        return updatedCount;
    }
}
