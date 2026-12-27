package com.expensemanager.domain;

/**
 * Pure, stateless financial math for ExpenseManager.
 * All monetary amounts are represented strictly in integer paise (1 rupee = 100 paise).
 */
public final class BudgetMath {

    public static final int THRESHOLD_PERCENT = 70;
    public static final int LIMIT_PERCENT = 100;

    private BudgetMath() {
    }

    public enum AlertLevel {
        OK,
        THRESHOLD_70,
        LIMIT_REACHED
    }

    public record RolloverResult(
            long remainingPaise,
            long nextDayCarryPaise,
            long walletAddPaise
    ) {
    }

    public record AlertStatus(
            int percentUsed,
            long amountLeftPaise,
            AlertLevel level,
            String message
    ) {
    }

    /**
     * Distributes a monthly budget B (in paise) across N days so that the sum of
     * all daily base limits from day 1..N equals B exactly:
     *   day(d) = floor(B * d / N) - floor(B * (d - 1) / N)
     */
    public static long dailyBaseLimitPaise(long monthlyBudgetPaise, int dayOfMonth, int daysInMonth) {
        return dailyBaseLimitPaise(monthlyBudgetPaise, dayOfMonth, daysInMonth, 1);
    }

    /**
     * Distributes a budget B (in paise) across the remaining days of the month starting from
     * effectiveFromDay through daysInMonth (inclusive), so that the sum of daily base limits
     * from day effectiveFromDay..daysInMonth equals B exactly:
     *   remainingDays = daysInMonth - effectiveFromDay + 1
     *   dayIndex      = dayOfMonth - effectiveFromDay + 1  (1..remainingDays)
     *   day(d)        = floor(B * dayIndex / remainingDays) - floor(B * (dayIndex - 1) / remainingDays)
     */
    public static long dailyBaseLimitPaise(
            long budgetPaise,
            int dayOfMonth,
            int daysInMonth,
            int effectiveFromDay
    ) {
        if (budgetPaise < 0) {
            throw new IllegalArgumentException("budgetPaise must be >= 0");
        }
        if (daysInMonth < 28 || daysInMonth > 31) {
            throw new IllegalArgumentException("daysInMonth must be between 28 and 31");
        }
        if (effectiveFromDay < 1 || effectiveFromDay > daysInMonth) {
            throw new IllegalArgumentException("effectiveFromDay must be between 1 and " + daysInMonth);
        }
        if (dayOfMonth < effectiveFromDay || dayOfMonth > daysInMonth) {
            throw new IllegalArgumentException("dayOfMonth must be between " + effectiveFromDay + " and " + daysInMonth);
        }

        int remainingDays = daysInMonth - effectiveFromDay + 1;
        int dayIndex = dayOfMonth - effectiveFromDay + 1;

        long cumulativeToday = Math.floorDiv(Math.multiplyExact(budgetPaise, dayIndex), remainingDays);
        long cumulativeYesterday = Math.floorDiv(Math.multiplyExact(budgetPaise, dayIndex - 1L), remainingDays);
        return cumulativeToday - cumulativeYesterday;
    }

    /**
     * Computes day-end rollover:
     * - If spent <= effectiveLimit: half of unspent (rounded down) carries to tomorrow,
     *   and the other half (including any odd paisa) is saved to the wallet.
     * - If spent > effectiveLimit (or effectiveLimit < 0): wallet receives 0 and the
     *   negative difference carries forward as a deduction from tomorrow's limit.
     */
    public static RolloverResult computeRollover(long effectiveLimitPaise, long spentPaise) {
        if (spentPaise < 0) {
            throw new IllegalArgumentException("spentPaise must be >= 0");
        }

        long delta = effectiveLimitPaise - spentPaise;
        if (delta >= 0) {
            long nextDayCarry = delta / 2;
            long walletAdd = delta - nextDayCarry;
            return new RolloverResult(delta, nextDayCarry, walletAdd);
        }
        return new RolloverResult(0L, delta, 0L);
    }

    /**
     * Computes the alert level and percent used for a day's effective limit and spending.
     */
    public static AlertStatus computeAlert(long effectiveLimitPaise, long spentPaise) {
        if (spentPaise < 0) {
            throw new IllegalArgumentException("spentPaise must be >= 0");
        }

        if (effectiveLimitPaise <= 0) {
            return new AlertStatus(
                    100,
                    0L,
                    AlertLevel.LIMIT_REACHED,
                    "No money is left for today."
            );
        }

        long amountLeft = Math.max(0L, effectiveLimitPaise - spentPaise);
        int percentUsed = (int) Math.min(999L, (spentPaise * 100L) / effectiveLimitPaise);

        if (spentPaise >= effectiveLimitPaise) {
            return new AlertStatus(
                    Math.max(100, percentUsed),
                    0L,
                    AlertLevel.LIMIT_REACHED,
                    "No money is left for today (" + Math.max(100, percentUsed) + "% used)."
            );
        }

        if (spentPaise * 100L >= effectiveLimitPaise * THRESHOLD_PERCENT) {
            return new AlertStatus(
                    percentUsed,
                    amountLeft,
                    AlertLevel.THRESHOLD_70,
                    "Threshold reached: " + percentUsed + "% of today's limit used."
            );
        }

        return new AlertStatus(
                percentUsed,
                amountLeft,
                AlertLevel.OK,
                percentUsed + "% of today's limit used."
        );
    }
}
