package com.dlocal.pm.application.port.in;

import com.dlocal.pm.domain.model.BalanceSummary;
import com.dlocal.pm.domain.model.DateRange;

public interface GetBalanceUseCase {
    BalanceSummary getBalance(String merchantId, DateRange range);
}
