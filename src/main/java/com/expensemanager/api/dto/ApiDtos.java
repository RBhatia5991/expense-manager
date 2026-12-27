package com.expensemanager.api.dto;

import com.expensemanager.domain.BudgetMath;
import com.expensemanager.domain.PaymentCategory;
import com.expensemanager.entity.DailyLedger;
import com.expensemanager.entity.Payment;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ApiDtos {

    private ApiDtos() {
    }

    public record SetBudgetRequest(
            @Min(value = 1, message = "Monthly budget must be at least 1 paisa")
            long monthlyBudgetPaise
    ) {
    }

    public record RecordPaymentRequest(
            @NotBlank(message = "idempotencyKey is required")
            @Size(max = 64)
            String idempotencyKey,

            @Min(value = 1, message = "amountPaise must be > 0")
            long amountPaise,

            @NotNull(message = "source is required")
            Payment.Source source,

            @Size(max = 120)
            String merchant,

            @Size(max = 255)
            String note,

            Instant occurredAt,

            PaymentCategory category,

            Boolean autoPay,

            @Size(max = 10)
            String mcc
    ) {
        public RecordPaymentRequest(
                String idempotencyKey,
                long amountPaise,
                Payment.Source source,
                String merchant,
                String note,
                Instant occurredAt
        ) {
            this(idempotencyKey, amountPaise, source, merchant, note, occurredAt, null, null, null);
        }
    }

    public record LearnMerchantMccRequest(
            @NotBlank(message = "merchant is required")
            @Size(max = 120)
            String merchant,

            @Size(max = 10)
            String mcc,

            PaymentCategory category
    ) {
    }

    public record LearnMerchantMccResponse(
            PaymentCategory category,
            boolean learned
    ) {
    }

    public record UpdatePaymentCategoryRequest(
            @NotNull(message = "category is required")
            PaymentCategory category,

            boolean rememberForMerchant
    ) {
    }

    public record PaymentDto(
            Long id,
            String idempotencyKey,
            long amountPaise,
            Payment.Source source,
            PaymentCategory category,
            String merchant,
            String note,
            Instant occurredAt,
            LocalDate ledgerDate
    ) {
        public static PaymentDto from(Payment p) {
            return new PaymentDto(
                    p.getId(),
                    p.getIdempotencyKey(),
                    p.getAmountPaise(),
                    p.getSource(),
                    p.getCategory(),
                    p.getMerchant(),
                    p.getNote(),
                    p.getOccurredAt(),
                    p.getLedgerDate()
            );
        }
    }

    public record CategoryTotalDto(
            PaymentCategory category,
            long totalPaise,
            int count
    ) {
    }

    public record AlertDto(
            int percentUsed,
            long amountLeftPaise,
            BudgetMath.AlertLevel level,
            String message
    ) {
        public static AlertDto from(BudgetMath.AlertStatus s) {
            return new AlertDto(s.percentUsed(), s.amountLeftPaise(), s.level(), s.message());
        }
    }

    public record TodaySummaryResponse(
            LocalDate date,
            boolean budgetConfigured,
            long monthlyBudgetPaise,
            long baseLimitPaise,
            long carryInPaise,
            long effectiveLimitPaise,
            long spentPaise,
            long amountLeftPaise,
            int percentUsed,
            AlertDto alert,
            long walletBalancePaise,
            List<CategoryTotalDto> categoryTotals,
            List<PaymentDto> todayPayments
    ) {
    }

    public record RecordPaymentResponse(
            boolean duplicate,
            PaymentDto payment,
            TodaySummaryResponse today
    ) {
    }

    public record DailyHistoryItemDto(
            LocalDate date,
            long baseLimitPaise,
            long carryInPaise,
            long effectiveLimitPaise,
            long spentPaise,
            long carryOutPaise,
            long walletAddedPaise,
            DailyLedger.Status status
    ) {
        public static DailyHistoryItemDto from(DailyLedger d) {
            return new DailyHistoryItemDto(
                    d.getLedgerDate(),
                    d.getBaseLimitPaise(),
                    d.getCarryInPaise(),
                    d.getEffectiveLimitPaise(),
                    d.getSpentPaise(),
                    d.getCarryOutPaise(),
                    d.getWalletAddedPaise(),
                    d.getStatus()
            );
        }
    }

    public record WalletEntryDto(
            LocalDate date,
            long amountPaise
    ) {
    }

    public record WalletSummaryResponse(
            long totalBalancePaise,
            List<WalletEntryDto> entries
    ) {
    }
}
