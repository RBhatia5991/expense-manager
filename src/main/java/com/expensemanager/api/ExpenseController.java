package com.expensemanager.api;

import com.expensemanager.api.dto.ApiDtos.*;
import com.expensemanager.security.AuthenticatedUser;
import com.expensemanager.service.BudgetLedgerService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class ExpenseController {

    private final BudgetLedgerService budgetLedgerService;

    public ExpenseController(BudgetLedgerService budgetLedgerService) {
        this.budgetLedgerService = budgetLedgerService;
    }

    @PutMapping("/budget")
    public TodaySummaryResponse setBudget(HttpServletRequest httpReq, @Valid @RequestBody SetBudgetRequest request) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        return budgetLedgerService.setMonthlyBudget(userId, request.monthlyBudgetPaise());
    }

    @GetMapping("/today")
    public TodaySummaryResponse getToday(HttpServletRequest httpReq) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        return budgetLedgerService.getTodaySummary(userId);
    }

    @PostMapping("/payments")
    public ResponseEntity<RecordPaymentResponse> recordPayment(
            HttpServletRequest httpReq,
            @Valid @RequestBody RecordPaymentRequest request
    ) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        RecordPaymentResponse response = budgetLedgerService.recordPayment(userId, request);
        HttpStatus status = response.duplicate() ? HttpStatus.OK : HttpStatus.CREATED;
        return ResponseEntity.status(status).body(response);
    }

    @PatchMapping("/payments/{id}/category")
    public TodaySummaryResponse updatePaymentCategory(
            HttpServletRequest httpReq,
            @PathVariable Long id,
            @Valid @RequestBody UpdatePaymentCategoryRequest request
    ) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        return budgetLedgerService.updatePaymentCategory(
                userId,
                id,
                request.category(),
                request.rememberForMerchant()
        );
    }

    @PostMapping("/merchants/learn-mcc")
    public LearnMerchantMccResponse learnMerchantMcc(
            HttpServletRequest httpReq,
            @Valid @RequestBody LearnMerchantMccRequest request
    ) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        return budgetLedgerService.learnMerchantMcc(userId, request);
    }

    @GetMapping("/history")
    public List<DailyHistoryItemDto> getHistory(
            HttpServletRequest httpReq,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        return budgetLedgerService.getHistory(userId, from, to);
    }

    @GetMapping("/wallet")
    public WalletSummaryResponse getWallet(HttpServletRequest httpReq) {
        Long userId = AuthenticatedUser.requireFrom(httpReq).userId();
        return budgetLedgerService.getWalletSummary(userId);
    }
}
