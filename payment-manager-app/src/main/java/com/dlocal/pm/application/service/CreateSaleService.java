package com.dlocal.pm.application.service;

import com.dlocal.pm.application.port.in.CreateSaleUseCase;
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

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public class CreateSaleService implements CreateSaleUseCase {
    private final MerchantVerificationPort merchantVerificationPort;
    private final TransactionRepository transactionRepository;
    private final ExchangeRatePort exchangeRatePort;
    private final IdGenerator idGenerator;
    private final DomainEventPublisher eventPublisher;
    private final Clock clock;

    public CreateSaleService(MerchantVerificationPort merchantVerificationPort,
                             TransactionRepository transactionRepository,
                             ExchangeRatePort exchangeRatePort,
                             IdGenerator idGenerator,
                             DomainEventPublisher eventPublisher,
                             Clock clock) {
        this.merchantVerificationPort = Objects.requireNonNull(merchantVerificationPort);
        this.transactionRepository = Objects.requireNonNull(transactionRepository);
        this.exchangeRatePort = Objects.requireNonNull(exchangeRatePort);
        this.idGenerator = Objects.requireNonNull(idGenerator);
        this.eventPublisher = Objects.requireNonNull(eventPublisher);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public TransactionId createSale(CreateSaleCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        MerchantId merchantId = MerchantId.of(command.getMerchantId());
        ExternalTransactionId externalTxId = ExternalTransactionId.of(command.getTransactionId());
        CurrencyCode currency = CurrencyCode.of(command.getCurrency());
        Money amount = Money.ofPositive(command.getAmount());

        if (!merchantVerificationPort.exists(merchantId)) {
            throw new MerchantNotFoundException(merchantId.value());
        }

        Optional<Transaction> existing = transactionRepository.findByMerchantAndExternalId(merchantId, externalTxId);
        if (existing.isPresent()) {
            return existing.get().getId();
        }

        Money amountUsd = exchangeRatePort.convertToUsd(currency, amount);
        TransactionId id = idGenerator.nextId();
        Instant now = clock.instant();
        Transaction tx = Transaction.createPending(id, merchantId, externalTxId, amountUsd, now);

        try {
            transactionRepository.insert(tx);
            eventPublisher.publish(new SaleCreatedEvent(id, merchantId, externalTxId, amountUsd, now));
            return id;
        } catch (DuplicateTransactionException ex) {
            return transactionRepository.findByMerchantAndExternalId(merchantId, externalTxId)
                    .map(Transaction::getId)
                    .orElseThrow(() -> ex);
        }
    }
}
