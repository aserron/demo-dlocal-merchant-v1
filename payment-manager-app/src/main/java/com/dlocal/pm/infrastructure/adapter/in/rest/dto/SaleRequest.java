package com.dlocal.pm.infrastructure.adapter.in.rest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public class SaleRequest {
    private String currency;
    private BigDecimal amount;
    @JsonProperty("transaction_id")
    private String transactionId;
    @JsonProperty("merchant_id")
    private String merchantId;

    public SaleRequest() {
    }

    public SaleRequest(String currency, BigDecimal amount, String transactionId, String merchantId) {
        this.currency = currency;
        this.amount = amount;
        this.transactionId = transactionId;
        this.merchantId = merchantId;
    }

    public String getCurrency() {
        return currency;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getMerchantId() {
        return merchantId;
    }
}
