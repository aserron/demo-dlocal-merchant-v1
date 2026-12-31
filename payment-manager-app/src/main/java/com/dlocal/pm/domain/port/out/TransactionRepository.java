package com.dlocal.pm.domain.port.out;

import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;
import com.dlocal.pm.domain.model.ExternalTransactionId;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.model.StatusUpdate;
import com.dlocal.pm.domain.model.Transaction;
import com.dlocal.pm.domain.model.TransactionId;
import java.util.List;
import java.util.Optional;

public interface TransactionRepository {
    Optional<Transaction> findById(TransactionId id);

    Optional<Transaction> findByMerchantAndExternalId(MerchantId merchantId, ExternalTransactionId txId);

    Transaction insert(Transaction transaction);

    BalanceSummary getBalance(MerchantId merchantId, DateRange range);

    List<Transaction> findAllPending();

    int[] updateStatusesIfPending(List<StatusUpdate> updates);
}
