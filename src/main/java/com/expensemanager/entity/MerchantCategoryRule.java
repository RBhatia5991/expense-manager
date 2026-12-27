package com.expensemanager.entity;

import com.expensemanager.domain.PaymentCategory;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
        name = "merchant_category_rule",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_merchant_rule_user_merchant",
                columnNames = {"user_id", "normalized_merchant"}
        )
)
public class MerchantCategoryRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "normalized_merchant", nullable = false, length = 120)
    private String normalizedMerchant;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 32)
    private PaymentCategory category;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MerchantCategoryRule() {
    }

    public MerchantCategoryRule(Long userId, String normalizedMerchant, PaymentCategory category, Instant updatedAt) {
        this.userId = userId;
        this.normalizedMerchant = normalizedMerchant;
        this.category = category;
        this.updatedAt = updatedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public String getNormalizedMerchant() {
        return normalizedMerchant;
    }

    public PaymentCategory getCategory() {
        return category;
    }

    public void setCategory(PaymentCategory category) {
        this.category = category;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
