package com.dlocal.simulator.model;

import java.util.Arrays;
import java.util.List;

public class SimulatorConfig {
    private String pmBaseUrl = envOrDefault("PM_BASE_URL", "http://localhost:8080");
    private String merchantBaseUrl = envOrDefault("MERCHANT_BASE_URL", "http://localhost:8081");
    private int rps = 2;
    private int duplicatePercent = 15;
    private int unknownMerchantPercent = 10;
    private List<String> merchants = Arrays.asList("merchant-1", "merchant-2", "merchant-3");
    private List<String> currencies = Arrays.asList("USD", "EUR", "BRL", "ARS", "UYU", "GBP");

    private static String envOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return (value == null || value.trim().isEmpty()) ? fallback : value.trim();
    }

    public String getPmBaseUrl() {
        return pmBaseUrl;
    }

    public void setPmBaseUrl(String pmBaseUrl) {
        if (pmBaseUrl != null && !pmBaseUrl.trim().isEmpty()) {
            this.pmBaseUrl = pmBaseUrl.trim().replaceAll("/+$", "");
        }
    }

    public String getMerchantBaseUrl() {
        return merchantBaseUrl;
    }

    public void setMerchantBaseUrl(String merchantBaseUrl) {
        if (merchantBaseUrl != null && !merchantBaseUrl.trim().isEmpty()) {
            this.merchantBaseUrl = merchantBaseUrl.trim().replaceAll("/+$", "");
        }
    }

    public int getRps() {
        return rps;
    }

    public void setRps(int rps) {
        this.rps = Math.max(1, Math.min(50, rps));
    }

    public int getDuplicatePercent() {
        return duplicatePercent;
    }

    public void setDuplicatePercent(int duplicatePercent) {
        this.duplicatePercent = Math.max(0, Math.min(90, duplicatePercent));
    }

    public int getUnknownMerchantPercent() {
        return unknownMerchantPercent;
    }

    public void setUnknownMerchantPercent(int unknownMerchantPercent) {
        this.unknownMerchantPercent = Math.max(0, Math.min(90, unknownMerchantPercent));
    }

    public List<String> getMerchants() {
        return merchants;
    }

    public void setMerchants(List<String> merchants) {
        if (merchants != null && !merchants.isEmpty()) {
            this.merchants = merchants;
        }
    }

    public List<String> getCurrencies() {
        return currencies;
    }

    public void setCurrencies(List<String> currencies) {
        if (currencies != null && !currencies.isEmpty()) {
            this.currencies = currencies;
        }
    }
}
