package com.dlocal.pm.infrastructure.adapter.out.http;

import com.dlocal.pm.domain.exception.ExternalServiceException;
import com.dlocal.pm.domain.model.MerchantId;
import com.dlocal.pm.domain.port.out.MerchantVerificationPort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Objects;

public class HttpMerchantVerificationAdapter implements MerchantVerificationPort {
    private final RestTemplate restTemplate;
    private final String baseUrl;

    public HttpMerchantVerificationAdapter(RestTemplate restTemplate, String baseUrl) {
        this.restTemplate = Objects.requireNonNull(restTemplate, "restTemplate is required");
        this.baseUrl = Objects.requireNonNull(baseUrl, "baseUrl is required").replaceAll("/+$", "");
    }

    @Override
    public boolean exists(MerchantId merchantId) {
        String url = baseUrl + "/check/{merchantId}";
        try {
            ResponseEntity<Void> response = restTemplate.getForEntity(url, Void.class, merchantId.value());
            return response.getStatusCode().is2xxSuccessful();
        } catch (HttpClientErrorException.NotFound ex) {
            return false;
        } catch (RestClientException ex) {
            throw new ExternalServiceException("Failed to verify merchant against " + baseUrl, ex);
        }
    }
}
