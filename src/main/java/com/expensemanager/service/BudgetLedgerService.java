package com.expensemanager.service;

import com.expensemanager.api.dto.ApiDtos.*;
import com.expensemanager.domain.BudgetMath;
import com.expensemanager.domain.CategoryClassifier;
import com.expensemanager.domain.MccMapper;
import com.expensemanager.domain.PaymentCategory;
import com.expensemanager.entity.AppUser;
import com.expensemanager.entity.DailyLedger;
import com.expensemanager.entity.MerchantCategoryRule;
import com.expensemanager.entity.MonthlyBudgetChange;
import com.expensemanager.entity.Payment;
import com.expensemanager.entity.WalletEntry;
import com.expensemanager.event.PaymentEventPublisher;
import com.expensemanager.event.PaymentRecordedEvent;
import com.expensemanager.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class BudgetLedgerService {

    private static final DateTimeFormatter YEAR_MONTH_FMT = DateTimeFormatter.ofPattern("yyyy-MM");
    private static final Duration MAX_FUTURE_SKEW = Duration.ofMinutes(5);

    private final AppUserRepository userRepo;
    private final MonthlyBudgetChangeRepository budgetRepo;
    private final DailyLedgerRepository ledgerRepo;
    private final PaymentRepository paymentRepo;
    private final WalletEntryRepository walletRepo;
    private final MerchantCategoryRuleRepository merchantRuleRepo;
    private final PaymentEventPublisher eventPublisher;
    private final Clock clock;
    private final ZoneId zoneId;

    public BudgetLedgerService(
            AppUserRepository userRepo,
            MonthlyBudgetChangeRepository budgetRepo,
            DailyLedgerRepository ledgerRepo,
            PaymentRepository paymentRepo,
            WalletEntryRepository walletRepo,
            MerchantCategoryRuleRepository merchantRuleRepo,
            PaymentEventPublisher eventPublisher,
            Clock clock,
            ZoneId zoneId
    ) {
        this.userRepo = userRepo;
        this.budgetRepo = budgetRepo;
        this.ledgerRepo = ledgerRepo;
        this.paymentRepo = paymentRepo;
        this.walletRepo = walletRepo;
        this.merchantRuleRepo = merchantRuleRepo;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
        this.zoneId = zoneId;
    }

    @Transactional
    public TodaySummaryResponse setMonthlyBudget(Long userId, long totalPaise) {
        if (totalPaise <= 0) {
            throw new IllegalArgumentException("Monthly budget must be greater than 0 paise");
        }

        Instant now = clock.instant();
        LocalDate today = now.atZone(zoneId).toLocalDate();
        String yearMonth = today.format(YEAR_MONTH_FMT);

        // Close all past days for this user first so historical days are never altered.
        DailyLedger todayLedger = ensureDaysUpTo(userId, today, now);

        // Option A (New Daily Rate): save effective rate starting from today's day-of-month.
        MonthlyBudgetChange change = budgetRepo
                .findByUserIdAndYearMonthAndEffectiveFromDay(userId, yearMonth, today.getDayOfMonth())
                .orElseGet(() -> new MonthlyBudgetChange(userId, yearMonth, today.getDayOfMonth(), totalPaise, now));
        change.setTotalPaise(totalPaise);
        change.setCreatedAt(now);
        budgetRepo.save(change);

        long newBaseLimit = BudgetMath.dailyBaseLimitPaise(
                totalPaise,
                today.getDayOfMonth(),
                today.lengthOfMonth(),
                today.getDayOfMonth()
        );
        todayLedger.setBaseLimitPaise(newBaseLimit);
        todayLedger.setUpdatedAt(now);
        ledgerRepo.save(todayLedger);

        return buildTodaySummary(userId, todayLedger);
    }

    @Transactional
    public TodaySummaryResponse getTodaySummary(Long userId) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zoneId).toLocalDate();
        DailyLedger todayLedger = ensureDaysUpTo(userId, today, now);
        return buildTodaySummary(userId, todayLedger);
    }

    @Transactional
    public RecordPaymentResponse recordPayment(Long userId, RecordPaymentRequest req) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zoneId).toLocalDate();

        // 1. Per-user idempotency check: safe retries never double-count.
        Optional<Payment> existing = paymentRepo.findByUserIdAndIdempotencyKey(userId, req.idempotencyKey());
        if (existing.isPresent()) {
            DailyLedger todayLedger = ensureDaysUpTo(userId, today, now);
            return new RecordPaymentResponse(true, PaymentDto.from(existing.get()), buildTodaySummary(userId, todayLedger));
        }

        Instant occurredAt = req.occurredAt() != null ? req.occurredAt() : now;
        if (occurredAt.isAfter(now.plus(MAX_FUTURE_SKEW))) {
            throw new IllegalArgumentException("occurredAt cannot be in the future");
        }

        LocalDate paymentDate = occurredAt.atZone(zoneId).toLocalDate();
        if (paymentDate.isAfter(today)) {
            paymentDate = today;
        }

        DailyLedger todayLedger = ensureDaysUpTo(userId, today, now);

        PaymentCategory resolvedCategory = resolvePaymentCategory(
                userId,
                req.category(),
                req.merchant(),
                req.note(),
                Boolean.TRUE.equals(req.autoPay()),
                req.mcc(),
                now
        );

        Payment saved = paymentRepo.save(new Payment(
                userId,
                req.idempotencyKey(),
                req.amountPaise(),
                req.source(),
                resolvedCategory,
                req.merchant(),
                req.note(),
                occurredAt,
                paymentDate,
                now
        ));

        if (paymentDate.equals(today)) {
            long updatedSpent = paymentRepo.sumAmountPaiseByUserIdAndLedgerDate(userId, today);
            todayLedger.setSpentPaise(updatedSpent);
            todayLedger.setUpdatedAt(now);
            ledgerRepo.save(todayLedger);
        } else {
            // Late-synced offline payment: deterministically recalculate for this user from paymentDate forward.
            todayLedger = recalculateFromDateThroughToday(userId, paymentDate, today, now);
        }

        BudgetMath.AlertStatus alertStatus = BudgetMath.computeAlert(
                todayLedger.getEffectiveLimitPaise(),
                todayLedger.getSpentPaise()
        );

        eventPublisher.publishPaymentRecorded(new PaymentRecordedEvent(
                saved.getId(),
                saved.getIdempotencyKey(),
                saved.getAmountPaise(),
                saved.getSource(),
                saved.getMerchant(),
                saved.getLedgerDate(),
                alertStatus,
                saved.getOccurredAt()
        ));

        return new RecordPaymentResponse(false, PaymentDto.from(saved), buildTodaySummary(userId, todayLedger));
    }

    @Transactional
    public TodaySummaryResponse updatePaymentCategory(
            Long userId,
            Long paymentId,
            PaymentCategory newCategory,
            boolean rememberForMerchant
    ) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zoneId).toLocalDate();

        Payment payment = paymentRepo.findByIdAndUserId(paymentId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found"));
        payment.setCategory(newCategory);
        paymentRepo.save(payment);

        if (rememberForMerchant && CategoryClassifier.isLearnableMerchant(payment.getMerchant())) {
            String normalized = CategoryClassifier.normalizeMerchant(payment.getMerchant());
            MerchantCategoryRule rule = merchantRuleRepo
                    .findByUserIdAndNormalizedMerchant(userId, normalized)
                    .orElseGet(() -> new MerchantCategoryRule(userId, normalized, newCategory, now));
            rule.setCategory(newCategory);
            rule.setUpdatedAt(now);
            merchantRuleRepo.save(rule);
        }

        DailyLedger todayLedger = ensureDaysUpTo(userId, today, now);
        return buildTodaySummary(userId, todayLedger);
    }

    @Transactional
    public LearnMerchantMccResponse learnMerchantMcc(Long userId, LearnMerchantMccRequest req) {
        Instant now = clock.instant();
        PaymentCategory category = req.category() != null
                ? req.category()
                : MccMapper.fromMcc(req.mcc())
                        .orElseGet(() -> CategoryClassifier.classify(req.merchant(), null, false));

        boolean learned = false;
        if (CategoryClassifier.isLearnableMerchant(req.merchant()) && category != PaymentCategory.MISCELLANEOUS) {
            String normalized = CategoryClassifier.normalizeMerchant(req.merchant());
            Optional<MerchantCategoryRule> existing =
                    merchantRuleRepo.findByUserIdAndNormalizedMerchant(userId, normalized);
            if (existing.isEmpty()) {
                merchantRuleRepo.save(new MerchantCategoryRule(userId, normalized, category, now));
                learned = true;
            } else {
                category = existing.get().getCategory();
            }
        }
        return new LearnMerchantMccResponse(category, learned);
    }

    private PaymentCategory resolvePaymentCategory(
            Long userId,
            PaymentCategory explicitCategory,
            String merchant,
            String note,
            boolean autoPay,
            String mcc,
            Instant now
    ) {
        if (explicitCategory != null) {
            return explicitCategory;
        }
        // Layer 1: User's personal learned merchant mapping always takes top priority.
        if (CategoryClassifier.isLearnableMerchant(merchant)) {
            String normalized = CategoryClassifier.normalizeMerchant(merchant);
            Optional<MerchantCategoryRule> learned = merchantRuleRepo.findByUserIdAndNormalizedMerchant(userId, normalized);
            if (learned.isPresent()) {
                return learned.get().getCategory();
            }
        }
        // Layer 2: Official 4-digit UPI Merchant Category Code (mc= from QR scan).
        Optional<PaymentCategory> fromMcc = MccMapper.fromMcc(mcc);
        if (fromMcc.isPresent()) {
            if (CategoryClassifier.isLearnableMerchant(merchant)) {
                String normalized = CategoryClassifier.normalizeMerchant(merchant);
                merchantRuleRepo.findByUserIdAndNormalizedMerchant(userId, normalized)
                        .orElseGet(() -> merchantRuleRepo.save(
                                new MerchantCategoryRule(userId, normalized, fromMcc.get(), now)
                        ));
            }
            return fromMcc.get();
        }
        // Layer 3: Priority brand, AutoPay, and keyword rules -> MISCELLANEOUS fallback.
        return CategoryClassifier.classify(merchant, note, autoPay);
    }

    @Transactional
    public List<DailyHistoryItemDto> getHistory(Long userId, LocalDate from, LocalDate to) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zoneId).toLocalDate();
        ensureDaysUpTo(userId, today, now);

        LocalDate effectiveFrom = from != null ? from : today.withDayOfMonth(1);
        LocalDate effectiveTo = to != null ? to : (from != null ? today : today.withDayOfMonth(today.lengthOfMonth()));
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new IllegalArgumentException("'from' date must be on or before 'to' date");
        }

        return ledgerRepo.findByUserIdAndLedgerDateBetweenOrderByLedgerDateDesc(userId, effectiveFrom, effectiveTo)
                .stream()
                .map(DailyHistoryItemDto::from)
                .toList();
    }

    @Transactional
    public WalletSummaryResponse getWalletSummary(Long userId) {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zoneId).toLocalDate();
        ensureDaysUpTo(userId, today, now);

        long total = walletRepo.sumTotalWalletPaiseByUserId(userId);
        List<WalletEntryDto> entries = walletRepo.findByUserIdOrderByLedgerDateDesc(userId)
                .stream()
                .map(w -> new WalletEntryDto(w.getLedgerDate(), w.getAmountPaise()))
                .toList();

        return new WalletSummaryResponse(total, entries);
    }

    @Transactional
    public void runMidnightRolloverForAllUsers() {
        Instant now = clock.instant();
        LocalDate today = now.atZone(zoneId).toLocalDate();
        for (AppUser user : userRepo.findAll()) {
            ensureDaysUpTo(user.getId(), today, now);
        }
    }

    DailyLedger ensureDaysUpTo(Long userId, LocalDate targetDate, Instant now) {
        Optional<DailyLedger> existingTarget = ledgerRepo.findByUserIdAndLedgerDate(userId, targetDate);
        Optional<DailyLedger> latestOpt = ledgerRepo.findTopByUserIdOrderByLedgerDateDesc(userId);

        if (latestOpt.isEmpty()) {
            long baseLimit = resolveDailyBaseLimitPaise(userId, targetDate);
            return ledgerRepo.save(new DailyLedger(userId, targetDate, baseLimit, 0L, now));
        }

        DailyLedger latest = latestOpt.get();
        if (!latest.getLedgerDate().isBefore(targetDate)) {
            DailyLedger ledger = existingTarget.orElse(latest);
            if (ledger.getStatus() == DailyLedger.Status.OPEN) {
                long expectedBase = resolveDailyBaseLimitPaise(userId, ledger.getLedgerDate());
                if (ledger.getBaseLimitPaise() != expectedBase) {
                    ledger.setBaseLimitPaise(expectedBase);
                    ledger.setUpdatedAt(now);
                    ledger = ledgerRepo.save(ledger);
                }
            }
            return ledger;
        }

        LocalDate cursor = latest.getLedgerDate();
        DailyLedger current = latest;

        while (cursor.isBefore(targetDate)) {
            if (current.getStatus() == DailyLedger.Status.OPEN) {
                closeDay(userId, current, now);
            }
            LocalDate nextDate = cursor.plusDays(1);
            long nextBase = resolveDailyBaseLimitPaise(userId, nextDate);
            long prevCarryOut = current.getCarryOutPaise();
            DailyLedger nextLedger = ledgerRepo.findByUserIdAndLedgerDate(userId, nextDate)
                    .orElseGet(() -> new DailyLedger(userId, nextDate, nextBase, prevCarryOut, now));
            nextLedger.setCarryInPaise(prevCarryOut);
            nextLedger.setUpdatedAt(now);
            current = ledgerRepo.save(nextLedger);
            cursor = nextDate;
        }

        return current;
    }

    private DailyLedger recalculateFromDateThroughToday(Long userId, LocalDate startDate, LocalDate today, Instant now) {
        long carryIn = ledgerRepo.findTopByUserIdAndLedgerDateLessThanOrderByLedgerDateDesc(userId, startDate)
                .map(DailyLedger::getCarryOutPaise)
                .orElse(0L);

        LocalDate cursor = startDate;
        DailyLedger last = null;

        while (!cursor.isAfter(today)) {
            final LocalDate day = cursor;
            final long dayCarryIn = carryIn;
            DailyLedger ledger = ledgerRepo.findByUserIdAndLedgerDate(userId, day)
                    .orElseGet(() -> new DailyLedger(userId, day, resolveDailyBaseLimitPaise(userId, day), dayCarryIn, now));

            ledger.setCarryInPaise(dayCarryIn);
            long daySpent = paymentRepo.sumAmountPaiseByUserIdAndLedgerDate(userId, day);
            ledger.setSpentPaise(daySpent);

            if (day.isBefore(today)) {
                closeDay(userId, ledger, now);
                carryIn = ledger.getCarryOutPaise();
            } else {
                ledger.setStatus(DailyLedger.Status.OPEN);
                ledger.setCarryOutPaise(0L);
                ledger.setWalletAddedPaise(0L);
                ledger.setClosedAt(null);
                ledger.setUpdatedAt(now);
                ledger = ledgerRepo.save(ledger);
            }

            last = ledger;
            cursor = cursor.plusDays(1);
        }

        return last;
    }

    private void closeDay(Long userId, DailyLedger ledger, Instant now) {
        BudgetMath.RolloverResult result = BudgetMath.computeRollover(
                ledger.getEffectiveLimitPaise(),
                ledger.getSpentPaise()
        );
        ledger.setCarryOutPaise(result.nextDayCarryPaise());
        ledger.setWalletAddedPaise(result.walletAddPaise());
        ledger.setStatus(DailyLedger.Status.CLOSED);
        if (ledger.getClosedAt() == null) {
            ledger.setClosedAt(now);
        }
        ledger.setUpdatedAt(now);
        ledgerRepo.save(ledger);

        upsertWalletEntry(userId, ledger.getLedgerDate(), result.walletAddPaise(), now);
    }

    private void upsertWalletEntry(Long userId, LocalDate ledgerDate, long amountPaise, Instant now) {
        Optional<WalletEntry> existing = walletRepo.findByUserIdAndLedgerDate(userId, ledgerDate);
        if (amountPaise > 0) {
            WalletEntry entry = existing.orElseGet(() -> new WalletEntry(userId, ledgerDate, amountPaise, now));
            entry.setAmountPaise(amountPaise);
            entry.setUpdatedAt(now);
            walletRepo.save(entry);
        } else {
            existing.ifPresent(walletRepo::delete);
        }
    }

    private Optional<MonthlyBudgetChange> resolveMonthlyBudgetChange(Long userId, LocalDate date) {
        String ym = date.format(YEAR_MONTH_FMT);
        return budgetRepo
                .findFirstByUserIdAndYearMonthAndEffectiveFromDayLessThanEqualOrderByEffectiveFromDayDesc(
                        userId, ym, date.getDayOfMonth()
                )
                .or(() -> budgetRepo.findFirstByUserIdAndYearMonthLessThanOrderByYearMonthDescEffectiveFromDayDesc(userId, ym));
    }

    private Optional<Long> resolveMonthlyBudgetPaise(Long userId, LocalDate date) {
        return resolveMonthlyBudgetChange(userId, date).map(MonthlyBudgetChange::getTotalPaise);
    }

    private long resolveDailyBaseLimitPaise(Long userId, LocalDate date) {
        String ym = date.format(YEAR_MONTH_FMT);
        return resolveMonthlyBudgetChange(userId, date)
                .map(change -> {
                    int effectiveFromDay = change.getYearMonth().equals(ym)
                            ? change.getEffectiveFromDay()
                            : 1;
                    return BudgetMath.dailyBaseLimitPaise(
                            change.getTotalPaise(),
                            date.getDayOfMonth(),
                            date.lengthOfMonth(),
                            effectiveFromDay
                    );
                })
                .orElse(0L);
    }

    private TodaySummaryResponse buildTodaySummary(Long userId, DailyLedger todayLedger) {
        Optional<Long> monthlyBudgetOpt = resolveMonthlyBudgetPaise(userId, todayLedger.getLedgerDate());
        boolean configured = monthlyBudgetOpt.isPresent();
        long monthlyBudget = monthlyBudgetOpt.orElse(0L);

        BudgetMath.AlertStatus alertStatus = configured
                ? BudgetMath.computeAlert(todayLedger.getEffectiveLimitPaise(), todayLedger.getSpentPaise())
                : new BudgetMath.AlertStatus(0, 0L, BudgetMath.AlertLevel.OK, "Set your monthly budget to get started.");

        List<PaymentDto> todayPayments = paymentRepo
                .findByUserIdAndLedgerDateOrderByOccurredAtDesc(userId, todayLedger.getLedgerDate())
                .stream()
                .map(PaymentDto::from)
                .toList();

        Map<PaymentCategory, long[]> agg = new EnumMap<>(PaymentCategory.class);
        for (PaymentCategory cat : PaymentCategory.values()) {
            agg.put(cat, new long[]{0L, 0L});
        }
        for (PaymentDto p : todayPayments) {
            long[] bucket = agg.get(p.category());
            bucket[0] += p.amountPaise();
            bucket[1] += 1;
        }
        List<CategoryTotalDto> categoryTotals = Arrays.stream(PaymentCategory.values())
                .map(cat -> new CategoryTotalDto(cat, agg.get(cat)[0], (int) agg.get(cat)[1]))
                .toList();

        long walletBalance = walletRepo.sumTotalWalletPaiseByUserId(userId);

        return new TodaySummaryResponse(
                todayLedger.getLedgerDate(),
                configured,
                monthlyBudget,
                todayLedger.getBaseLimitPaise(),
                todayLedger.getCarryInPaise(),
                todayLedger.getEffectiveLimitPaise(),
                todayLedger.getSpentPaise(),
                alertStatus.amountLeftPaise(),
                alertStatus.percentUsed(),
                AlertDto.from(alertStatus),
                walletBalance,
                categoryTotals,
                todayPayments
        );
    }
}
