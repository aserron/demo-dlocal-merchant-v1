package com.dlocal.pm.application.port.in;

import com.dlocal.pm.domain.model.TransactionId;
import java.math.BigDecimal;

public interface CreateSaleUseCase {
    TransactionId createSale(CreateSaleCommand command);

    final class CreateSaleCommand {
        private final String currency;
        private final BigDecimal amount;
        private final String transactionId;
        private final String merchantId;

        public CreateSaleCommand(String currency, BigDecimal amount, String transactionId, String merchantId) {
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
}
