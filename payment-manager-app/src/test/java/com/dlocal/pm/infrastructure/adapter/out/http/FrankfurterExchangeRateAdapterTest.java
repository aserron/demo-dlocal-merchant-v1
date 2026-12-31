package com.dlocal.pm.infrastructure.adapter.out.http;

import com.dlocal.pm.domain.exception.ExchangeRateUnavailableException;
import com.dlocal.pm.domain.exception.InvalidRequestException;
import com.dlocal.pm.domain.model.CurrencyCode;
import com.dlocal.pm.domain.model.Money;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.ResourceAccessException;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FrankfurterExchangeRateAdapterTest {

    @Test
    void shortCircuitsUsdWithoutExternalCall() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        FrankfurterExchangeRateAdapter adapter = new FrankfurterExchangeRateAdapter(
                restTemplate, "https://api.frankfurter.dev/v1/latest?from=USD",
                Duration.ofSeconds(30), Duration.ofSeconds(300), Duration.ofSeconds(10), Clock.systemUTC());

        Money converted = adapter.convertToUsd(CurrencyCode.of("USD"), Money.ofPositive(new BigDecimal("25.00")));
        assertEquals(new BigDecimal("25.00"), converted.amount());
        verifyNoInteractions(restTemplate);
    }

    @Test
    void convertsUsdBasedRatesAndCachesFor30Seconds() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T05:00:00Z"));
        when(restTemplate.getForObject(anyString(), eq(FrankfurterExchangeRateAdapter.FrankfurterResponse.class)))
                .thenReturn(usdResponse("0.80", "5.00"));

        FrankfurterExchangeRateAdapter adapter = new FrankfurterExchangeRateAdapter(
                restTemplate, "https://api.frankfurter.dev/v1/latest?from=USD",
                Duration.ofSeconds(30), Duration.ofSeconds(300), Duration.ofSeconds(10), clock);

        // 80 EUR / 0.80 = 100.00 USD
        assertEquals(new BigDecimal("100.00"),
                adapter.convertToUsd(CurrencyCode.of("EUR"), Money.ofPositive(new BigDecimal("80"))).amount());

        clock.advanceSeconds(20);
        // 50 BRL / 5.00 = 10.00 USD (cached)
        assertEquals(new BigDecimal("10.00"),
                adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("50"))).amount());
        verify(restTemplate, times(1)).getForObject(anyString(), eq(FrankfurterExchangeRateAdapter.FrankfurterResponse.class));

        clock.advanceSeconds(15);
        adapter.convertToUsd(CurrencyCode.of("EUR"), Money.ofPositive(new BigDecimal("8")));
        verify(restTemplate, times(2)).getForObject(anyString(), eq(FrankfurterExchangeRateAdapter.FrankfurterResponse.class));
    }

    @Test
    void rejectsUnsupportedCurrencyAndFallsBackToStaleOnTimeout() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T05:00:00Z"));
        when(restTemplate.getForObject(anyString(), eq(FrankfurterExchangeRateAdapter.FrankfurterResponse.class)))
                .thenReturn(usdResponse("0.80", "5.00"))
                .thenThrow(new ResourceAccessException("Read timed out"));

        FrankfurterExchangeRateAdapter adapter = new FrankfurterExchangeRateAdapter(
                restTemplate, "https://api.frankfurter.dev/v1/latest?from=USD",
                Duration.ofSeconds(30), Duration.ofSeconds(120), Duration.ofSeconds(10), clock);

        assertThrows(InvalidRequestException.class,
                () -> adapter.convertToUsd(CurrencyCode.of("ARS"), Money.ofPositive(new BigDecimal("1000"))));

        clock.advanceSeconds(35);
        assertEquals(new BigDecimal("10.00"),
                adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("50"))).amount());

        clock.advanceSeconds(100);
        assertThrows(ExchangeRateUnavailableException.class,
                () -> adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("50"))));
    }

    private static FrankfurterExchangeRateAdapter.FrankfurterResponse usdResponse(String eur, String brl) {
        FrankfurterExchangeRateAdapter.FrankfurterResponse response = new FrankfurterExchangeRateAdapter.FrankfurterResponse();
        response.base = "USD";
        response.date = "2026-12-30";
        Map<String, BigDecimal> rates = new HashMap<>();
        rates.put("EUR", new BigDecimal(eur));
        rates.put("BRL", new BigDecimal(brl));
        response.rates = rates;
        return response;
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
