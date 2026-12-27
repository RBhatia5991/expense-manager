package com.expensemanager.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "wallet_entry",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_wallet_user_date",
                columnNames = {"user_id", "ledger_date"}
        )
)
public class WalletEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "ledger_date", nullable = false)
    private LocalDate ledgerDate;

    @Column(name = "amount_paise", nullable = false)
    private long amountPaise;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WalletEntry() {
    }

    public WalletEntry(Long userId, LocalDate ledgerDate, long amountPaise, Instant updatedAt) {
        this.userId = userId;
        this.ledgerDate = ledgerDate;
        this.amountPaise = amountPaise;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public LocalDate getLedgerDate() {
        return ledgerDate;
    }

    public long getAmountPaise() {
        return amountPaise;
    }

    public void setAmountPaise(long amountPaise) {
        this.amountPaise = amountPaise;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
