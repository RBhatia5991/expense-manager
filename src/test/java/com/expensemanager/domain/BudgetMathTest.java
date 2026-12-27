package com.expensemanager.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BudgetMathTest {

    @Test
    void dailyBaseLimitsAlwaysSumExactlyToMonthlyBudget() {
        long[] budgets = {1_000_000L, 3_000_001L, 123_456_789L, 100L, 7L};
        int[] monthLengths = {28, 29, 30, 31};

        for (long budget : budgets) {
            for (int days : monthLengths) {
                long sum = 0;
                for (int d = 1; d <= days; d++) {
                    long daily = BudgetMath.dailyBaseLimitPaise(budget, d, days);
                    assertThat(daily).isGreaterThanOrEqualTo(0L);
                    sum += daily;
                }
                assertThat(sum)
                        .as("Sum for budget=%d, days=%d", budget, days)
                        .isEqualTo(budget);
            }
        }
    }

    @Test
    void midMonthBudgetDistributesAcrossRemainingDaysInclusive() {
        // Dec 27 (31-day month): 5 days left (Dec 27..31) -> ₹5,000 / 5 = ₹1,000/day
        long sum5 = 0;
        for (int d = 27; d <= 31; d++) {
            long daily = BudgetMath.dailyBaseLimitPaise(500_000L, d, 31, 27);
            assertThat(daily).isEqualTo(100_000L);
            sum5 += daily;
        }
        assertThat(sum5).isEqualTo(500_000L);

        // Dec 28 (31-day month): 4 days left (Dec 28..31) -> ₹5,000 / 4 = ₹1,250/day
        long sum4 = 0;
        for (int d = 28; d <= 31; d++) {
            long daily = BudgetMath.dailyBaseLimitPaise(500_000L, d, 31, 28);
            assertThat(daily).isEqualTo(125_000L);
            sum4 += daily;
        }
        assertThat(sum4).isEqualTo(500_000L);

        // Dec 31 (last day): 1 day left -> ₹5,000 / 1 = ₹5,000
        assertThat(BudgetMath.dailyBaseLimitPaise(500_000L, 31, 31, 31)).isEqualTo(500_000L);

        // Arbitrary uneven budget across remaining days always sums exactly to budget
        long budget = 500_003L;
        for (int startDay = 1; startDay <= 31; startDay++) {
            long sum = 0;
            for (int d = startDay; d <= 31; d++) {
                sum += BudgetMath.dailyBaseLimitPaise(budget, d, 31, startDay);
            }
            assertThat(sum).as("Sum from startDay=%d", startDay).isEqualTo(budget);
        }
    }

    @Test
    void rolloverMatchesAllHldTableExamples() {
        // Row 1: Limit ₹1,000, Spent ₹500 -> Left ₹500, Tomorrow ₹250, Wallet ₹250
        var r1 = BudgetMath.computeRollover(100_000L, 50_000L);
        assertThat(r1.remainingPaise()).isEqualTo(50_000L);
        assertThat(r1.nextDayCarryPaise()).isEqualTo(25_000L);
        assertThat(r1.walletAddPaise()).isEqualTo(25_000L);

        // Row 2: Limit ₹1,000, Spent ₹900 -> Left ₹100, Tomorrow ₹50, Wallet ₹50
        var r2 = BudgetMath.computeRollover(100_000L, 90_000L);
        assertThat(r2.remainingPaise()).isEqualTo(10_000L);
        assertThat(r2.nextDayCarryPaise()).isEqualTo(5_000L);
        assertThat(r2.walletAddPaise()).isEqualTo(5_000L);

        // Row 3: Limit ₹1,000, Spent ₹0 -> Left ₹1,000, Tomorrow ₹500, Wallet ₹500
        var r3 = BudgetMath.computeRollover(100_000L, 0L);
        assertThat(r3.remainingPaise()).isEqualTo(100_000L);
        assertThat(r3.nextDayCarryPaise()).isEqualTo(50_000L);
        assertThat(r3.walletAddPaise()).isEqualTo(50_000L);

        // Row 4: Limit ₹1,000, Spent ₹1,300 -> Left ₹0, Tomorrow -₹300, Wallet ₹0
        var r4 = BudgetMath.computeRollover(100_000L, 130_000L);
        assertThat(r4.remainingPaise()).isEqualTo(0L);
        assertThat(r4.nextDayCarryPaise()).isEqualTo(-30_000L);
        assertThat(r4.walletAddPaise()).isEqualTo(0L);
    }

    @Test
    void rolloverHandlesOddPaiseAndNegativeEffectiveLimit() {
        // 101 paise unspent -> floor(101/2) = 50 to tomorrow, 51 to wallet
        var odd = BudgetMath.computeRollover(101L, 0L);
        assertThat(odd.nextDayCarryPaise()).isEqualTo(50L);
        assertThat(odd.walletAddPaise()).isEqualTo(51L);

        // Cascading overspend: effective limit is -₹100, spent ₹0 -> carry forward -₹100
        var neg = BudgetMath.computeRollover(-10_000L, 0L);
        assertThat(neg.remainingPaise()).isEqualTo(0L);
        assertThat(neg.nextDayCarryPaise()).isEqualTo(-10_000L);
        assertThat(neg.walletAddPaise()).isEqualTo(0L);
    }

    @Test
    void alertsTriggerAtExact70And100Percent() {
        assertThat(BudgetMath.computeAlert(100_000L, 69_999L).level())
                .isEqualTo(BudgetMath.AlertLevel.OK);

        var at70 = BudgetMath.computeAlert(100_000L, 70_000L);
        assertThat(at70.level()).isEqualTo(BudgetMath.AlertLevel.THRESHOLD_70);
        assertThat(at70.percentUsed()).isEqualTo(70);
        assertThat(at70.amountLeftPaise()).isEqualTo(30_000L);

        var at100 = BudgetMath.computeAlert(100_000L, 100_000L);
        assertThat(at100.level()).isEqualTo(BudgetMath.AlertLevel.LIMIT_REACHED);
        assertThat(at100.amountLeftPaise()).isEqualTo(0L);

        var negativeLimit = BudgetMath.computeAlert(-5_000L, 0L);
        assertThat(negativeLimit.level()).isEqualTo(BudgetMath.AlertLevel.LIMIT_REACHED);
        assertThat(negativeLimit.percentUsed()).isEqualTo(100);
    }
}
