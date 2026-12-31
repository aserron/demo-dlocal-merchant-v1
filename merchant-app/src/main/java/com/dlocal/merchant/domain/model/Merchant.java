package com.dlocal.merchant.domain.model;

import java.time.Instant;
import java.util.Objects;

public final class Merchant {
    private final MerchantId id;
    private final String name;
    private final Instant createdAt;

    public Merchant(MerchantId id, String name, Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id is required");
        this.name = Objects.requireNonNull(name, "name is required");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public MerchantId getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
