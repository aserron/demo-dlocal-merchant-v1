package com.dlocal.merchant.infrastructure.adapter.in.rest;

import com.dlocal.merchant.application.port.in.CheckMerchantUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Objects;

@RestController
public class MerchantController {
    private final CheckMerchantUseCase checkMerchantUseCase;

    public MerchantController(CheckMerchantUseCase checkMerchantUseCase) {
        this.checkMerchantUseCase = Objects.requireNonNull(checkMerchantUseCase, "checkMerchantUseCase is required");
    }

    @GetMapping("/check/{merchantId}")
    public ResponseEntity<Void> check(@PathVariable("merchantId") String merchantId) {
        boolean found = checkMerchantUseCase.exists(merchantId);
        return found ? ResponseEntity.ok().build() : ResponseEntity.notFound().build();
    }
}
