package com.spendee.scheduler;

import com.spendee.service.RecurringExpenseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class RecurringExpenseScheduler {

    private static final Logger log = LoggerFactory.getLogger(RecurringExpenseScheduler.class);

    private final RecurringExpenseService recurringExpenseService;

    public RecurringExpenseScheduler(RecurringExpenseService recurringExpenseService) {
        this.recurringExpenseService = recurringExpenseService;
    }

    /**
     * Runs daily at 00:05 server time to generate due recurring transactions idempotently.
     */
    @Scheduled(cron = "0 5 0 * * *")
    public void runDailyRecurringJob() {
        int count = recurringExpenseService.processDueRecurringExpenses();
        if (count > 0) {
            log.info("Generated {} due recurring expense transaction(s).", count);
        }
    }
}
