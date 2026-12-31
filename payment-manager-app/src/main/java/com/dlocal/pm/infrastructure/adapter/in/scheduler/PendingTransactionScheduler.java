package com.dlocal.pm.infrastructure.adapter.in.scheduler;

import com.dlocal.pm.application.port.in.ProcessPendingTransactionsUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.Objects;

public class PendingTransactionScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(PendingTransactionScheduler.class);

    private final ProcessPendingTransactionsUseCase useCase;

    public PendingTransactionScheduler(ProcessPendingTransactionsUseCase useCase) {
        this.useCase = Objects.requireNonNull(useCase);
    }

    @Scheduled(fixedDelayString = "${batch.interval.ms:30000}", initialDelayString = "${batch.initial.delay.ms:30000}")
    public void run() {
        int processed = useCase.processPending();
        if (processed > 0) {
            LOG.info("Batch settled {} PENDING transaction(s)", processed);
        } else {
            LOG.debug("Batch run found no PENDING transactions");
        }
    }
}
