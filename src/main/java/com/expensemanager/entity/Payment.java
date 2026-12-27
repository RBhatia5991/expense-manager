package com.expensemanager.entity;

import com.expensemanager.domain.PaymentCategory;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "payment",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_payment_user_idempotency",
                columnNames = {"user_id", "idempotency_key"}
        )
)
public class Payment {

    public enum Source {
        MANUAL,
        SMS,
        APP_PAY
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "idempotency_key", nullable = false, length = 64)
    private String idempotencyKey;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 16)
    private Source source;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 32)
    private PaymentCategory category;

    @Column(name = "merchant", length = 120)
    private String merchant;

    @Column(name = "note", length = 255)
    private String note;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "ledger_date", nullable = false)
    private LocalDate ledgerDate;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Payment() {
    }

    public Payment(
            Long userId,
            String idempotencyKey,
            long amountPaise,
            Source source,
            PaymentCategory category,
            String merchant,
            String note,
            Instant occurredAt,
            LocalDate ledgerDate,
            Instant createdAt
    ) {
        this.userId = userId;
        this.idempotencyKey = idempotencyKey;
        this.amountPaise = amountPaise;
        this.source = source;
        this.category = category != null ? category : PaymentCategory.MISCELLANEOUS;
        this.merchant = merchant;
        this.note = note;
        this.occurredAt = occurredAt;
        this.ledgerDate = ledgerDate;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public Source getSource() {
        return source;
    }

    public PaymentCategory getCategory() {
        return category;
    }

    public void setCategory(PaymentCategory category) {
        this.category = category;
    }

    public String getMerchant() {
        return merchant;
    }

    public String getNote() {
        return note;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public LocalDate getLedgerDate() {
        return ledgerDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
