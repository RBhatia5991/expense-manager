package com.expensemanager.event;

import com.expensemanager.domain.BudgetMath;
import com.expensemanager.entity.Payment;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Domain event published whenever a new payment is persisted.
 * Keeps side effects (logging, future push/Kafka publishing) decoupled from ledger accounting.
 */
public record PaymentRecordedEvent(
        Long paymentId,
        String idempotencyKey,
        long amountPaise,
        Payment.Source source,
        String merchant,
        LocalDate ledgerDate,
        BudgetMath.AlertStatus alertStatus,
        Instant occurredAt
) {
}
