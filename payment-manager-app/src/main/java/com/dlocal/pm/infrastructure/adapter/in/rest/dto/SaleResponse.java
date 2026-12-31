package com.dlocal.pm.infrastructure.adapter.in.rest.dto;

public class SaleResponse {
    private final String id;

    public SaleResponse(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }
}
