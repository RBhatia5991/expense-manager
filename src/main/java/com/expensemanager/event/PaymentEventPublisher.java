package com.expensemanager.event;

/**
 * Clean abstraction for publishing payment events.
 * Today backed by Spring ApplicationEventPublisher (zero extra infra);
 * can be swapped for Kafka / Outbox later without touching core business logic.
 */
public interface PaymentEventPublisher {
    void publishPaymentRecorded(PaymentRecordedEvent event);
}
