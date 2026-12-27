package com.expensemanager.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
        name = "daily_ledger",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_daily_ledger_user_date",
                columnNames = {"user_id", "ledger_date"}
        )
)
public class DailyLedger {

    public enum Status {
        OPEN,
        CLOSED
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "ledger_date", nullable = false)
    private LocalDate ledgerDate;

    @Column(name = "base_limit_paise", nullable = false)
    private long baseLimitPaise;

    @Column(name = "carry_in_paise", nullable = false)
    private long carryInPaise;

    @Column(name = "effective_limit_paise", nullable = false)
    private long effectiveLimitPaise;

    @Column(name = "spent_paise", nullable = false)
    private long spentPaise;

    @Column(name = "carry_out_paise", nullable = false)
    private long carryOutPaise;

    @Column(name = "wallet_added_paise", nullable = false)
    private long walletAddedPaise;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private Status status;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected DailyLedger() {
    }

    public DailyLedger(Long userId, LocalDate ledgerDate, long baseLimitPaise, long carryInPaise, Instant now) {
        this.userId = userId;
        this.ledgerDate = ledgerDate;
        this.baseLimitPaise = baseLimitPaise;
        this.carryInPaise = carryInPaise;
        this.effectiveLimitPaise = baseLimitPaise + carryInPaise;
        this.spentPaise = 0L;
        this.carryOutPaise = 0L;
        this.walletAddedPaise = 0L;
        this.status = Status.OPEN;
        this.updatedAt = now;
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

    public long getBaseLimitPaise() {
        return baseLimitPaise;
    }

    public void setBaseLimitPaise(long baseLimitPaise) {
        this.baseLimitPaise = baseLimitPaise;
        this.effectiveLimitPaise = this.baseLimitPaise + this.carryInPaise;
    }

    public long getCarryInPaise() {
        return carryInPaise;
    }

    public void setCarryInPaise(long carryInPaise) {
        this.carryInPaise = carryInPaise;
        this.effectiveLimitPaise = this.baseLimitPaise + this.carryInPaise;
    }

    public long getEffectiveLimitPaise() {
        return effectiveLimitPaise;
    }

    public long getSpentPaise() {
        return spentPaise;
    }

    public void setSpentPaise(long spentPaise) {
        this.spentPaise = spentPaise;
    }

    public long getCarryOutPaise() {
        return carryOutPaise;
    }

    public void setCarryOutPaise(long carryOutPaise) {
        this.carryOutPaise = carryOutPaise;
    }

    public long getWalletAddedPaise() {
        return walletAddedPaise;
    }

    public void setWalletAddedPaise(long walletAddedPaise) {
        this.walletAddedPaise = walletAddedPaise;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public void setClosedAt(Instant closedAt) {
        this.closedAt = closedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
