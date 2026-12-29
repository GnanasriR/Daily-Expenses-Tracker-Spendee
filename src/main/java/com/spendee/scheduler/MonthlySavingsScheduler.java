package com.spendee.scheduler;

import com.spendee.service.MonthlySavingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class MonthlySavingsScheduler {

    private static final Logger log = LoggerFactory.getLogger(MonthlySavingsScheduler.class);

    private final MonthlySavingsService monthlySavingsService;

    public MonthlySavingsScheduler(MonthlySavingsService monthlySavingsService) {
        this.monthlySavingsService = monthlySavingsService;
    }

    /**
     * Runs at 00:01 on the 1st of every month to close the previous month and add
     * any remaining income (after expenses, recurring payments, goal contributions,
     * and split expenses) to the user's Total Savings amount.
     */
    @Scheduled(cron = "0 1 0 1 * *")
    public void rolloverPreviousMonthSavings() {
        int closedCount = monthlySavingsService.closePreviousMonthForAllUsers();
        if (closedCount > 0) {
            log.info("Rolled over monthly savings for {} user account(s).", closedCount);
        }
    }
}
