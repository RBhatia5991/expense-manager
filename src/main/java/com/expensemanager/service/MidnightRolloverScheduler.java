package com.expensemanager.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MidnightRolloverScheduler {

    private static final Logger log = LoggerFactory.getLogger(MidnightRolloverScheduler.class);

    private final BudgetLedgerService budgetLedgerService;

    public MidnightRolloverScheduler(BudgetLedgerService budgetLedgerService) {
        this.budgetLedgerService = budgetLedgerService;
    }

    @Scheduled(cron = "5 0 0 * * *", zone = "${app.timezone:Asia/Kolkata}")
    public void executeMidnightRollover() {
        log.info("Running scheduled midnight rollover for all users");
        budgetLedgerService.runMidnightRolloverForAllUsers();
    }
}
