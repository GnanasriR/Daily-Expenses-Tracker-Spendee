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
     * Runs daily at 00:05 server time to notify users of overdue uncleared recurring payments.
     * Recurring payments are never auto-deducted until explicitly marked cleared.
     */
    @Scheduled(cron = "0 5 0 * * *")
    public void runDailyRecurringJob() {
        int count = recurringExpenseService.notifyOverdueRecurringExpenses();
        if (count > 0) {
            log.info("Sent overdue reminders for {} uncleared recurring expense(s).", count);
        }
    }
}
