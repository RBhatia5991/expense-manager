package com.expensemanager.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
public class SpringPaymentEventPublisher implements PaymentEventPublisher {

    private final ApplicationEventPublisher delegate;

    public SpringPaymentEventPublisher(ApplicationEventPublisher delegate) {
        this.delegate = delegate;
    }

    @Override
    public void publishPaymentRecorded(PaymentRecordedEvent event) {
        delegate.publishEvent(event);
    }
}
