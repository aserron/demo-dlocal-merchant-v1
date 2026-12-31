package com.dlocal.pm.infrastructure.adapter.out.http;

import com.dlocal.pm.domain.exception.ExchangeRateUnavailableException;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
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
        when(restTemplate.getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class)))
                .thenReturn(validResponse("1.20", "6.00"));

        FixerExchangeRateAdapter adapter = new FixerExchangeRateAdapter(
                restTemplate, "http://fixer.test/latest", "secret", Duration.ofSeconds(30), clock);

        assertEquals(new BigDecimal("1.20"), adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("6"))).amount());

        clock.advanceSeconds(29);
        assertEquals(new BigDecimal("2.40"), adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("12"))).amount());
        verify(restTemplate, times(1)).getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class));

        clock.advanceSeconds(2);
        adapter.convertToUsd(CurrencyCode.of("EUR"), Money.ofPositive(new BigDecimal("10")));
        verify(restTemplate, times(2)).getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class));
    }

    @Test
    void fallsBackToStaleCacheWithinMaxStaleWindowAndBacksOffOnTimeout() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        MutableClock clock = new MutableClock(Instant.parse("2026-12-31T05:00:00Z"));
        when(restTemplate.getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class)))
                .thenReturn(validResponse("1.20", "6.00"))
                .thenThrow(new ResourceAccessException("Read timed out"));

        FixerExchangeRateAdapter adapter = new FixerExchangeRateAdapter(
                restTemplate, "http://fixer.test/latest", "secret",
                Duration.ofSeconds(30), Duration.ofSeconds(120), Duration.ofSeconds(10), clock);

        // Warm cache
        assertEquals(new BigDecimal("1.20"), adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("6"))).amount());

        // TTL expires, fixer times out -> uses stale cache
        clock.advanceSeconds(35);
        assertEquals(new BigDecimal("1.20"), adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("6"))).amount());
        verify(restTemplate, times(2)).getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class));

        // Within 10s backoff -> does NOT call fixer again
        clock.advanceSeconds(5);
        assertEquals(new BigDecimal("1.20"), adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("6"))).amount());
        verify(restTemplate, times(2)).getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class));

        // Past maxStale (120s) -> throws
        clock.advanceSeconds(100);
        assertThrows(ExchangeRateUnavailableException.class,
                () -> adapter.convertToUsd(CurrencyCode.of("BRL"), Money.ofPositive(new BigDecimal("6"))));
    }

    @Test
    void surfacesFixerErrorPayloadWithoutLeakingApiKey() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        FixerExchangeRateAdapter.FixerResponse errorResp = new FixerExchangeRateAdapter.FixerResponse();
        errorResp.success = false;
        errorResp.error = new FixerExchangeRateAdapter.FixerError();
        errorResp.error.code = 101;
        errorResp.error.info = "Invalid access key";

        when(restTemplate.getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class)))
                .thenReturn(errorResp);

        FixerExchangeRateAdapter adapter = new FixerExchangeRateAdapter(
                restTemplate, "http://fixer.test/latest", "super-secret-key",
                Duration.ofSeconds(30), Duration.ofSeconds(300), Duration.ofSeconds(10), Clock.systemUTC());

        ExchangeRateUnavailableException ex = assertThrows(ExchangeRateUnavailableException.class,
                () -> adapter.convertToUsd(CurrencyCode.of("EUR"), Money.ofPositive(new BigDecimal("10"))));
        assertTrue(ex.getMessage().contains("101"));
        assertTrue(!ex.getMessage().contains("super-secret-key"));
    }

    private static FixerExchangeRateAdapter.FixerResponse validResponse(String usd, String brl) {
        FixerExchangeRateAdapter.FixerResponse response = new FixerExchangeRateAdapter.FixerResponse();
        response.success = true;
        response.base = "EUR";
        Map<String, BigDecimal> rates = new HashMap<>();
        rates.put("EUR", BigDecimal.ONE);
        rates.put("USD", new BigDecimal(usd));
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
