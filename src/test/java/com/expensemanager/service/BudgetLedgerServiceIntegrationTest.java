package com.expensemanager.service;

import com.expensemanager.api.dto.ApiDtos.RecordPaymentRequest;
import com.expensemanager.entity.AppUser;
import com.expensemanager.entity.Payment;
import com.expensemanager.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;

import java.time.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class BudgetLedgerServiceIntegrationTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    static class MutableClock extends Clock {
        private Instant current = ZonedDateTime.of(2026, 4, 1, 10, 0, 0, 0, IST).toInstant();

        void setIst(int year, int month, int day, int hour, int minute) {
            this.current = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, IST).toInstant();
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current;
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock testClock() {
            return new MutableClock();
        }
    }

    @Autowired
    private MutableClock clock;

    @Autowired
    private BudgetLedgerService service;

    @Autowired
    private AppUserRepository userRepo;

    @Autowired
    private PaymentRepository paymentRepo;

    @Autowired
    private DailyLedgerRepository ledgerRepo;

    @Autowired
    private MonthlyBudgetChangeRepository budgetRepo;

    @Autowired
    private WalletEntryRepository walletRepo;

    private Long userId;

    @BeforeEach
    void cleanDb() {
        paymentRepo.deleteAll();
        walletRepo.deleteAll();
        ledgerRepo.deleteAll();
        budgetRepo.deleteAll();
        clock.setIst(2026, 4, 1, 10, 0);

        userId = userRepo.findByEmailIgnoreCase("ledger-test@example.com")
                .map(AppUser::getId)
                .orElseGet(() -> userRepo.save(new AppUser(
                        AppUser.Role.USER,
                        "Ledger Tester",
                        "ledger-test@example.com",
                        null,
                        AppUser.AuthProvider.GOOGLE,
                        "google:ledger-test@example.com",
                        AppUser.Platform.IOS,
                        "1.0.0",
                        clock.instant()
                )).getId());
    }

    @Test
    void fullLifecycleRolloverIdempotencyAndLateOfflineSync() {
        // April 1: Set ₹30,000 budget (30 days -> ₹1,000/day = 100,000 paise)
        var day1 = service.setMonthlyBudget(userId, 3_000_000L);
        assertThat(day1.baseLimitPaise()).isEqualTo(100_000L);
        assertThat(day1.effectiveLimitPaise()).isEqualTo(100_000L);

        // Spend ₹500 on April 1
        var req1 = new RecordPaymentRequest(
                "key-1", 50_000L, Payment.Source.MANUAL, "Cafe", "Lunch", clock.instant()
        );
        var resp1 = service.recordPayment(userId, req1);
        assertThat(resp1.duplicate()).isFalse();
        assertThat(resp1.today().spentPaise()).isEqualTo(50_000L);
        assertThat(resp1.today().percentUsed()).isEqualTo(50);

        // Safe retry with the same idempotencyKey -> must NOT double-count
        var retry = service.recordPayment(userId, req1);
        assertThat(retry.duplicate()).isTrue();
        assertThat(retry.today().spentPaise()).isEqualTo(50_000L);

        // Advance to April 2 (10:00 IST) -> April 1 closes: ₹500 left -> ₹250 tomorrow, ₹250 wallet
        clock.setIst(2026, 4, 2, 10, 0);
        var day2 = service.getTodaySummary(userId);
        assertThat(day2.baseLimitPaise()).isEqualTo(100_000L);
        assertThat(day2.carryInPaise()).isEqualTo(25_000L);
        assertThat(day2.effectiveLimitPaise()).isEqualTo(125_000L);
        assertThat(day2.walletBalancePaise()).isEqualTo(25_000L);

        // Late offline payment arrives on April 2 for April 1 at 23:55 IST (₹300)
        // Now April 1 spent = ₹800 -> left = ₹200 -> ₹100 tomorrow, ₹100 wallet!
        Instant lateOccurredAt = ZonedDateTime.of(2026, 4, 1, 23, 55, 0, 0, IST).toInstant();
        var lateResp = service.recordPayment(userId, new RecordPaymentRequest(
                "key-late", 30_000L, Payment.Source.SMS, "Swiggy", "Dinner", lateOccurredAt
        ));
        assertThat(lateResp.today().carryInPaise()).isEqualTo(10_000L);
        assertThat(lateResp.today().effectiveLimitPaise()).isEqualTo(110_000L);
        assertThat(lateResp.today().walletBalancePaise()).isEqualTo(10_000L);

        // Mid-month budget change on April 2 to ₹45,000 across 29 remaining days of April (Apr 2..30)
        // floor(4_500_000 / 29) = 155_172 paise (₹1,551.72/day)
        var updatedDay2 = service.setMonthlyBudget(userId, 4_500_000L);
        assertThat(updatedDay2.baseLimitPaise()).isEqualTo(155_172L);
        assertThat(updatedDay2.carryInPaise()).isEqualTo(10_000L);
        assertThat(updatedDay2.effectiveLimitPaise()).isEqualTo(165_172L);
        assertThat(updatedDay2.walletBalancePaise()).isEqualTo(10_000L);
    }
}
