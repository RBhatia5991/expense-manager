package com.expensemanager.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "monthly_budget_change",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_budget_user_month_day",
                columnNames = {"user_id", "year_month", "effective_from_day"}
        )
)
public class MonthlyBudgetChange {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "year_month", nullable = false, length = 7)
    private String yearMonth;

    @Column(name = "effective_from_day", nullable = false)
    private int effectiveFromDay;

    @Column(name = "total_paise", nullable = false)
    private long totalPaise;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MonthlyBudgetChange() {
    }

    public MonthlyBudgetChange(Long userId, String yearMonth, int effectiveFromDay, long totalPaise, Instant createdAt) {
        this.userId = userId;
        this.yearMonth = yearMonth;
        this.effectiveFromDay = effectiveFromDay;
        this.totalPaise = totalPaise;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getYearMonth() {
        return yearMonth;
    }

    public int getEffectiveFromDay() {
        return effectiveFromDay;
    }

    public long getTotalPaise() {
        return totalPaise;
    }

    public void setTotalPaise(long totalPaise) {
        this.totalPaise = totalPaise;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
