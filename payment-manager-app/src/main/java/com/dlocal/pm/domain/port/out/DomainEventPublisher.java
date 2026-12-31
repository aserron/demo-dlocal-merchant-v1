package com.dlocal.pm.domain.port.out;

public interface DomainEventPublisher {
    void publish(Object event);
}
