package com.dlocal.pm.infrastructure.adapter.out.event;

import com.dlocal.pm.domain.port.out.DomainEventPublisher;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Objects;

public class SpringDomainEventPublisher implements DomainEventPublisher {
    private final ApplicationEventPublisher delegate;

    public SpringDomainEventPublisher(ApplicationEventPublisher delegate) {
        this.delegate = Objects.requireNonNull(delegate);
    }

    @Override
    public void publish(Object event) {
        delegate.publishEvent(event);
    }
}
