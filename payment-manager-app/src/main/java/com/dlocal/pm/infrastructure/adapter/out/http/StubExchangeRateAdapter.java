package com.dlocal.pm.infrastructure.adapter.out.http;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import com.dlocal.pm.domain.model.CurrencyCode;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.port.out.ExchangeRatePort;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.HashMap;
import java.util.Map;

/**
 * Deterministic stub FX adapter enabled via the "mock-fx" Spring profile for offline demos.
 */
public class StubExchangeRateAdapter implements ExchangeRatePort {
    private static final Map<String, BigDecimal> EUR_BASED_RATES = new HashMap<>();

    static {
        EUR_BASED_RATES.put("EUR", BigDecimal.ONE);
        EUR_BASED_RATES.put("USD", new BigDecimal("1.10"));
        EUR_BASED_RATES.put("ARS", new BigDecimal("1100.00"));
        EUR_BASED_RATES.put("BRL", new BigDecimal("6.00"));
        EUR_BASED_RATES.put("UYU", new BigDecimal("44.00"));
        EUR_BASED_RATES.put("GBP", new BigDecimal("0.85"));
    }

    @Override
    public Money convertToUsd(CurrencyCode sourceCurrency, Money amount) {
        if (sourceCurrency.isUsd()) {
            return amount;
        }
        BigDecimal sourceRate = EUR_BASED_RATES.get(sourceCurrency.code());
        if (sourceRate == null) {
            throw new InvalidRequestException("Unsupported currency in mock-fx profile: " + sourceCurrency.code());
        }
        BigDecimal factor = EUR_BASED_RATES.get("USD").divide(sourceRate, MathContext.DECIMAL64);
        return Money.ofPositive(amount.amount().multiply(factor, MathContext.DECIMAL64));
    }
}
