package com.expensemanager.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Fires ONLY after the database transaction commits cleanly.
 * Future server-side push or analytics hooks plug right in here.
 */
@Component
public class PaymentEventLogger {

    private static final Logger log = LoggerFactory.getLogger(PaymentEventLogger.class);

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPaymentRecorded(PaymentRecordedEvent event) {
        log.info(
                "Payment committed: id={}, amountPaise={}, date={}, source={}, alert={} ({}%)",
                event.paymentId(),
                event.amountPaise(),
                event.ledgerDate(),
                event.source(),
                event.alertStatus().level(),
                event.alertStatus().percentUsed()
        );
    }
}
