package com.dlocal.pm.domain.model;

import com.dlocal.pm.domain.exception.InvalidRequestException;
import com.dlocal.pm.infrastructure.adapter.in.rest.dto.SaleRequest;
import com.dlocal.pm.infrastructure.adapter.out.http.FixerExchangeRateAdapter;
import com.dlocal.pm.infrastructure.adapter.out.http.StubExchangeRateAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Guards monetary calculations against IEEE-754 floating-point drift, rounding bugs,
 * non-terminating FX cross-rate divisions, sub-cent underflow, and large-value loss.
 */
class MoneyPrecisionTest {

    @Test
    void avoidsIeee754BinaryFloatDrift() {
        BigDecimal sum = new BigDecimal("0.10").add(new BigDecimal("0.20"));
        assertEquals(new BigDecimal("0.30"), Money.ofPositive(sum).amount());

        BigDecimal repeated = new BigDecimal("0.1").add(new BigDecimal("0.1")).add(new BigDecimal("0.1"));
        assertEquals("0.30", Money.ofPositive(repeated).toString());
    }

    @Test
    void appliesHalfUpRoundingAtHalfCentBoundaries() {
        assertEquals(new BigDecimal("1.01"), Money.ofPositive(new BigDecimal("1.005")).amount());
        assertEquals(new BigDecimal("2.35"), Money.ofPositive(new BigDecimal("2.345")).amount());
        assertEquals(new BigDecimal("1.00"), Money.ofPositive(new BigDecimal("1.0049")).amount());
    }

    @Test
    void rejectsSubCentFxConversionThatRoundsToZero() {
        StubExchangeRateAdapter stub = new StubExchangeRateAdapter();
        assertThrows(InvalidRequestException.class,
                () -> stub.convertToUsd(CurrencyCode.of("ARS"), Money.ofPositive(new BigDecimal("0.01"))));
    }

    @Test
    void handlesNonTerminatingCrossRateDivisionCleanly() {
        RestTemplate restTemplate = mock(RestTemplate.class);
        FixerExchangeRateAdapter.FixerResponse response = new FixerExchangeRateAdapter.FixerResponse();
        response.success = true;
        response.base = "EUR";
        Map<String, BigDecimal> rates = new HashMap<>();
        rates.put("EUR", BigDecimal.ONE);
        rates.put("USD", new BigDecimal("1.10"));
        rates.put("XYZ", new BigDecimal("3.00"));
        response.rates = rates;
        when(restTemplate.getForObject(anyString(), eq(FixerExchangeRateAdapter.FixerResponse.class)))
                .thenReturn(response);

        FixerExchangeRateAdapter adapter = new FixerExchangeRateAdapter(
                restTemplate, "http://fixer.test/latest", "key", Duration.ofSeconds(30),
                Clock.fixed(Instant.parse("2026-12-31T05:00:00Z"), ZoneOffset.UTC));

        // 100 * (1.10 / 3.00) = 36.6666... -> 36.67
        Money usd = adapter.convertToUsd(CurrencyCode.of("XYZ"), Money.ofPositive(new BigDecimal("100.00")));
        assertEquals(new BigDecimal("36.67"), usd.amount());
    }

    @Test
    void preservesPrecisionForLargeDecimal19_2Amounts() {
        BigDecimal large = new BigDecimal("9999999999999999.99");
        assertEquals("9999999999999999.99", Money.ofPositive(large).toString());
    }

    @Test
    void balanceSummaryNormalizesNullsAndScalesToTwoDecimals() {
        BalanceSummary summary = new BalanceSummary(new BigDecimal("12.3"), null, new BigDecimal("0.005"));
        assertEquals(new BigDecimal("12.30"), summary.getTotalPaid());
        assertEquals(new BigDecimal("0.00"), summary.getTotalPending());
        assertEquals(new BigDecimal("0.01"), summary.getTotalRejected());
    }

    @Test
    void jacksonDeserializesSaleAmountAsExactBigDecimal() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        String json = "{\"currency\":\"USD\",\"amount\":1234567890123456.78,\"transaction_id\":\"t1\",\"merchant_id\":\"m1\"}";
        SaleRequest request = mapper.readValue(json, SaleRequest.class);
        assertEquals(new BigDecimal("1234567890123456.78"), request.getAmount());
        assertEquals("1234567890123456.78", Money.ofPositive(request.getAmount()).toString());
    }
}
