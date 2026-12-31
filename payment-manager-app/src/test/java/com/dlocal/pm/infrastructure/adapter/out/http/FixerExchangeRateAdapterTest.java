package com.dlocal.pm.infrastructure.adapter.out.http;

import com.dlocal.pm.domain.model.CurrencyCode;
import com.dlocal.pm.domain.model.Money;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FixerExchangeRateAdapterTest {

    @Test
    void shortCircuitsUsdWithoutExternalCall() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        FixerExchangeRateAdapter adapter = new FixerExchangeRateAdapter(
                restTemplate, "http://fixer.test/latest", "key", Duration.ofSeconds(30), Clock.systemUTC());

        Money converted = adapter.convertToUsd(CurrencyCode.of("USD"), Money.ofPositive(new BigDecimal("19.99")));

        assertEquals(new BigDecimal("19.99"), converted.amount());
        verifyNoInteractions(restTemplate);
    }

    @Test
    void cachesRatesFor30SecondsAndRefreshesAfterwards() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T05:00:00Z"));
        FixerExchangeRateAdapter.FixerResponse response = new FixerExchangeRateAdapter.FixerResponse();
        response.success = true;
        response.base = "EUR";
        Map<String, BigDecimal> rates = new HashMap<>();
        rates.put("EUR", BigDecimal.ONE);
        rates.put("USD", new BigDecimal("1.20"));
        rates.put("BRL", new BigDecimal("6.00"));
        response.rates = rates;

        when(restTemplate.getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class)))
                .thenReturn(response);

        FixerExchangeRateAdapter adapter = new FixerExchangeRateAdapter(
                restTemplate, "http://fixer.test/latest", "secret", Duration.ofSeconds(30), clock);

        // 6.00 BRL -> (1.20 / 6.00) * 6.00 = 1.20 USD
        assertEquals(new BigDecimal("1.20"), adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("6"))).amount());

        // Advance 29s: MUST reuse cache
        clock.advanceSeconds(29);
        assertEquals(new BigDecimal("2.40"), adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("12"))).amount());
        verify(restTemplate, times(1)).getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class));

        // Advance +2s (total 31s): MUST refresh
        clock.advanceSeconds(2);
        adapter.convertToUsd(CurrencyCode.of("EUR"), Money.ofPositive(new BigDecimal("10")));
        verify(restTemplate, times(2)).getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class));
    }

    private static final class MutableClock extends Clock {
        private Instant current;

        private MutableClock(Instant initial) {
            this.current = initial;
        }

        void advanceSeconds(long seconds) {
            this.current = this.current.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }
}
