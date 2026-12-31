package com.dlocal.pm.infrastructure.adapter.out.http;

import com.dlocal.pm.domain.exception.ExchangeRateUnavailableException;
import com.dlocal.pm.domain.exception.InvalidRequestException;
import com.dlocal.pm.domain.model.CurrencyCode;
import com.dlocal.pm.domain.model.Money;
import com.dlocal.pm.domain.port.out.ExchangeRatePort;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;

/**
 * Default live FX adapter using Frankfurter (ECB-backed, no API key required):
 * https://api.frankfurter.dev/v1/latest?from=USD
 * Includes single-flight 30s caching, failure backoff, and bounded stale-cache fallback.
 */
public class FrankfurterExchangeRateAdapter implements ExchangeRatePort {
    private static final Logger LOG = LoggerFactory.getLogger(FrankfurterExchangeRateAdapter.class);
    private static final String USD = "USD";

    private final RestTemplate restTemplate;
    private final String apiUrl;
    private final Duration cacheDuration;
    private final Duration maxStaleDuration;
    private final Duration failureBackoff;
    private final Clock clock;

    private CachedRates cachedRates;
    private Instant nextRetryAt;

    public FrankfurterExchangeRateAdapter(RestTemplate restTemplate,
                                          String apiUrl,
                                          Duration cacheDuration,
                                          Duration maxStaleDuration,
                                          Duration failureBackoff,
                                          Clock clock) {
        this.restTemplate = Objects.requireNonNull(restTemplate);
        this.apiUrl = Objects.requireNonNull(apiUrl);
        this.cacheDuration = Objects.requireNonNull(cacheDuration);
        this.maxStaleDuration = Objects.requireNonNull(maxStaleDuration);
        this.failureBackoff = Objects.requireNonNull(failureBackoff);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Money convertToUsd(CurrencyCode sourceCurrency, Money amount) {
        if (sourceCurrency.isUsd()) {
            return amount;
        }
        CachedRates snapshot = getRatesWithCache();
        BigDecimal sourceRate = snapshot.rates.get(sourceCurrency.code());
        if (sourceRate == null || sourceRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Unsupported currency: " + sourceCurrency.code());
        }

        BigDecimal converted;
        if (USD.equalsIgnoreCase(snapshot.base)) {
            converted = amount.amount().divide(sourceRate, MathContext.DECIMAL64);
        } else {
            BigDecimal usdRate = snapshot.rates.get(USD);
            if (usdRate == null || usdRate.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ExchangeRateUnavailableException("USD rate unavailable from Frankfurter");
            }
            BigDecimal factor = usdRate.divide(sourceRate, MathContext.DECIMAL64);
            converted = amount.amount().multiply(factor, MathContext.DECIMAL64);
        }
        return Money.ofPositive(converted);
    }

    private synchronized CachedRates getRatesWithCache() {
        Instant now = clock.instant();
        if (cachedRates != null && Duration.between(cachedRates.fetchedAt, now).compareTo(cacheDuration) < 0) {
            return cachedRates;
        }
        if (nextRetryAt != null && now.isBefore(nextRetryAt)) {
            return fallbackOrThrow(now, new ExchangeRateUnavailableException(
                    "Frankfurter API in failure backoff until " + nextRetryAt));
        }

        try {
            CachedRates fresh = fetchRatesFromApi();
            cachedRates = fresh;
            nextRetryAt = null;
            return fresh;
        } catch (ExchangeRateUnavailableException ex) {
            nextRetryAt = clock.instant().plus(failureBackoff);
            return fallbackOrThrow(clock.instant(), ex);
        }
    }

    private CachedRates fallbackOrThrow(Instant now, ExchangeRateUnavailableException cause) {
        if (cachedRates != null && Duration.between(cachedRates.fetchedAt, now).compareTo(maxStaleDuration) <= 0) {
            LOG.warn("Using stale Frankfurter rates from {} due to error: {}", cachedRates.fetchedAt, cause.getMessage());
            return cachedRates;
        }
        throw cause;
    }

    private CachedRates fetchRatesFromApi() {
        try {
            FrankfurterResponse response = restTemplate.getForObject(apiUrl, FrankfurterResponse.class);
            if (response == null || response.rates == null || response.rates.isEmpty()) {
                throw new ExchangeRateUnavailableException("Frankfurter API returned an empty rates response");
            }
            String base = response.base == null ? USD : response.base.trim();
            return new CachedRates(clock.instant(), base, Collections.unmodifiableMap(response.rates));
        } catch (RestClientException ex) {
            throw new ExchangeRateUnavailableException("Failed to fetch exchange rates from Frankfurter API", ex);
        }
    }

    private static final class CachedRates {
        private final Instant fetchedAt;
        private final String base;
        private final Map<String, BigDecimal> rates;

        private CachedRates(Instant fetchedAt, String base, Map<String, BigDecimal> rates) {
            this.fetchedAt = fetchedAt;
            this.base = base;
            this.rates = rates;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FrankfurterResponse {
        public String base;
        public String date;
        public Map<String, BigDecimal> rates;
    }
}
