package com.dlocal.merchant.infrastructure.adapter.in.rest;

import com.dlocal.merchant.domain.exception.InvalidMerchantIdException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Collections;
import java.util.Map;

@RestControllerAdvice
public class MerchantExceptionHandler {

    @ExceptionHandler(InvalidMerchantIdException.class)
    public ResponseEntity<Map<String, String>> handleInvalidMerchantId(InvalidMerchantIdException ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Collections.singletonMap("error", ex.getMessage()));
    }
}
