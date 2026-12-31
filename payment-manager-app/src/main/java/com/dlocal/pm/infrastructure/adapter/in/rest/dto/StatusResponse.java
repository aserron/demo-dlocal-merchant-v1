package com.dlocal.pm.infrastructure.adapter.in.rest.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public class StatusResponse {
    private final String id;
    private final String date;
    @JsonProperty("transaction_id")
    private final String transactionId;
    @JsonProperty("merchant_id")
    private final String merchantId;
    @JsonProperty("amount_usd")
    private final BigDecimal amountUsd;
    private final String status;

    public StatusResponse(String id, String date, String transactionId, String merchantId, BigDecimal amountUsd, String status) {
        this.id = id;
        this.date = date;
        this.transactionId = transactionId;
        this.merchantId = merchantId;
        this.amountUsd = amountUsd;
        this.status = status;
    }

    public String getId() {
        return id;
    }

    public String getDate() {
        return date;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public BigDecimal getAmountUsd() {
        return amountUsd;
    }

    public String getStatus() {
        return status;
    }
}
