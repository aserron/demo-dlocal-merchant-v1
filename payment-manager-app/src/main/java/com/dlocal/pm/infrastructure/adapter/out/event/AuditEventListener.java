package com.dlocal.pm.infrastructure.adapter.out.event;

import com.dlocal.pm.domain.event.SaleCreatedEvent;
import com.dlocal.pm.domain.event.TransactionSettledEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;

public class AuditEventListener {
    private static final Logger LOG = LoggerFactory.getLogger(AuditEventListener.class);

    @EventListener
    public void onSaleCreated(SaleCreatedEvent event) {
        LOG.info("AUDIT sale_created id={} merchant={} tx_id={} amount_usd={}",
                event.getTransactionId(), event.getMerchantId(), event.getExternalTransactionId(), event.getAmountUsd());
    }

    @EventListener
    public void onTransactionSettled(TransactionSettledEvent event) {
        LOG.info("AUDIT tx_settled id={} status={}", event.getTransactionId(), event.getNewStatus());
    }
}
