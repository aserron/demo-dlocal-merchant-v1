package com.dlocal.pm.domain.port.out;

import com.dlocal.pm.domain.model.CurrencyCode;
import com.dlocal.pm.domain.model.Money;

public interface ExchangeRatePort {
    Money convertToUsd(CurrencyCode sourceCurrency, Money amount);
}
