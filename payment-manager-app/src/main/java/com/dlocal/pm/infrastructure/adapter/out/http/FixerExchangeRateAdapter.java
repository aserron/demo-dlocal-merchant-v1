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
 * Queries fixer.io at most once every cacheDuration (default 30 seconds).
 * Supports EUR-based free-tier responses via cross-rate conversion to USD.
 * Includes single-flight locking, failure backoff, and bounded stale-cache fallback.
 */
public class FixerExchangeRateAdapter implements ExchangeRatePort {
    private static final Logger LOG = LoggerFactory.getLogger(FixerExchangeRateAdapter.class);
    private static final String USD = "USD";

    private final RestTemplate restTemplate;
    private final String apiUrl;
    private final String apiKey;
    private final Duration cacheDuration;
    private final Duration maxStaleDuration;
    private final Duration failureBackoff;
    private final Clock clock;

    private CachedRates cachedRates;
    private Instant nextRetryAt;

    public FixerExchangeRateAdapter(RestTemplate restTemplate,
                                    String apiUrl,
                                    String apiKey,
                                    Duration cacheDuration,
                                    Clock clock) {
        this(restTemplate, apiUrl, apiKey, cacheDuration, Duration.ofMinutes(5), Duration.ofSeconds(10), clock);
    }

    public FixerExchangeRateAdapter(RestTemplate restTemplate,
                                    String apiUrl,
                                    String apiKey,
                                    Duration cacheDuration,
                                    Duration maxStaleDuration,
                                    Duration failureBackoff,
                                    Clock clock) {
        this.restTemplate = Objects.requireNonNull(restTemplate);
        this.apiUrl = Objects.requireNonNull(apiUrl);
        this.apiKey = apiKey == null ? "" : apiKey.trim();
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
        Map<String, BigDecimal> rates = getRatesWithCache();
        BigDecimal usdRate = rates.get(USD);
        BigDecimal sourceRate = rates.get(sourceCurrency.code());

        if (usdRate == null || usdRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ExchangeRateUnavailableException("USD rate unavailable from fixer.io");
        }
        if (sourceRate == null || sourceRate.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidRequestException("Unsupported currency: " + sourceCurrency.code());
        }

        BigDecimal factor = usdRate.divide(sourceRate, MathContext.DECIMAL64);
        BigDecimal converted = amount.amount().multiply(factor, MathContext.DECIMAL64);
        return Money.ofPositive(converted);
    }

    private synchronized Map<String, BigDecimal> getRatesWithCache() {
        Instant now = clock.instant();
        if (cachedRates != null && Duration.between(cachedRates.fetchedAt, now).compareTo(cacheDuration) < 0) {
            return cachedRates.rates;
        }
        if (nextRetryAt != null && now.isBefore(nextRetryAt)) {
            return fallbackOrThrow(now, new ExchangeRateUnavailableException(
                    "fixer.io in failure backoff until " + nextRetryAt));
        }

        try {
            Map<String, BigDecimal> fresh = fetchRatesFromApi();
            cachedRates = new CachedRates(clock.instant(), fresh);
            nextRetryAt = null;
            return fresh;
        } catch (ExchangeRateUnavailableException ex) {
            nextRetryAt = clock.instant().plus(failureBackoff);
            return fallbackOrThrow(clock.instant(), ex);
        }
    }

    private Map<String, BigDecimal> fallbackOrThrow(Instant now, ExchangeRateUnavailableException cause) {
        if (cachedRates != null && Duration.between(cachedRates.fetchedAt, now).compareTo(maxStaleDuration) <= 0) {
            LOG.warn("Using stale fixer.io rates from {} due to error: {}", cachedRates.fetchedAt, cause.getMessage());
            return cachedRates.rates;
        }
        throw cause;
    }

    private Map<String, BigDecimal> fetchRatesFromApi() {
        String requestUrl = apiKey.isEmpty() ? apiUrl : apiUrl + (apiUrl.contains("?") ? "&" : "?") + "access_key=" + apiKey;
        try {
            FixerResponse response = restTemplate.getForObject(requestUrl, FixerResponse.class);
            if (response == null) {
                throw new ExchangeRateUnavailableException("fixer.io returned an empty body");
            }
            if (!response.success) {
                String details = response.error == null
                        ? "unknown error"
                        : "code=" + response.error.code + ", info=" + response.error.info;
                throw new ExchangeRateUnavailableException("fixer.io returned failure: " + details);
            }
            if (response.rates == null || response.rates.isEmpty()) {
                throw new ExchangeRateUnavailableException("fixer.io returned empty rates map");
            }
            return Collections.unmodifiableMap(response.rates);
        } catch (RestClientException ex) {
            throw new ExchangeRateUnavailableException("Failed to fetch exchange rates from fixer.io", ex);
        }
    }

    private static final class CachedRates {
        private final Instant fetchedAt;
        private final Map<String, BigDecimal> rates;

        private CachedRates(Instant fetchedAt, Map<String, BigDecimal> rates) {
            this.fetchedAt = fetchedAt;
            this.rates = rates;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FixerResponse {
        public boolean success = true;
        public String base;
        public Map<String, BigDecimal> rates;
        public FixerError error;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class FixerError {
        public int code;
        public String info;
    }
}
