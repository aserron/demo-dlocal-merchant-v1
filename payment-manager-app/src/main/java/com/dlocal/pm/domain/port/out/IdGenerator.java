package com.dlocal.pm.domain.port.out;

import com.dlocal.pm.domain.model.TransactionId;

public interface IdGenerator {
    TransactionId nextId();
}
