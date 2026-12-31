package com.dlocal.pm.application.port.in;

import com.dlocal.pm.domain.model.Transaction;

public interface GetTransactionStatusUseCase {
    Transaction getById(String id);
}
