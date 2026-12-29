package com.spendee.service;

import com.spendee.dto.RecurringExpenseDto;
import com.spendee.dto.RecurringExpenseDto.RecurringSummaryResponse;
import com.spendee.dto.RecurringExpenseRequest;
import com.spendee.exception.BusinessValidationException;
import com.spendee.exception.ResourceNotFoundException;
import com.spendee.model.*;
import com.spendee.repository.ExpenseRepository;
import com.spendee.repository.RecurringExpenseRepository;
import com.spendee.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Service
public class RecurringExpenseService {

    private final RecurringExpenseRepository recurringExpenseRepository;
    private final TransactionRepository transactionRepository;
    private final ExpenseRepository expenseRepository;
    private final CategoryService categoryService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final NotificationService notificationService;
    private final ValidationService validationService;

    public RecurringExpenseService(
            RecurringExpenseRepository recurringExpenseRepository,
            TransactionRepository transactionRepository,
            ExpenseRepository expenseRepository,
            CategoryService categoryService,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            NotificationService notificationService,
            ValidationService validationService) {
        this.recurringExpenseRepository = recurringExpenseRepository;
        this.transactionRepository = transactionRepository;
        this.expenseRepository = expenseRepository;
        this.categoryService = categoryService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.notificationService = notificationService;
        this.validationService = validationService;
    }

    @Transactional(readOnly = true)
    public RecurringSummaryResponse getSummary(User user) {
        LocalDate today = LocalDate.now();
        List<RecurringExpense> list = recurringExpenseRepository.findByUserIdOrderByNextPaymentDateAscIdDesc(user.getId());
        List<RecurringExpenseDto> all = new ArrayList<>();
        List<RecurringExpenseDto> upcoming = new ArrayList<>();
        List<RecurringExpenseDto> overdue = new ArrayList<>();
        BigDecimal monthlyEstimate = BigDecimal.ZERO;

        for (RecurringExpense r : list) {
            RecurringExpenseDto dto = toDto(r, today);
            all.add(dto);
            if (r.isActive()) {
                if (dto.overdue()) {
                    overdue.add(dto);
                } else {
                    upcoming.add(dto);
                }
                monthlyEstimate = monthlyEstimate.add(toMonthlyEquivalent(r.getAmount(), r.getFrequency()));
            }
        }

        return new RecurringSummaryResponse(
                all,
                upcoming,
                overdue,
                monthlyEstimate.setScale(2, RoundingMode.HALF_UP),
                validationService.extractCurrencySymbol(user.getCurrency())
        );
    }

    @Transactional
    public RecurringExpenseDto createRecurring(User user, RecurringExpenseRequest request) {
        Category category = categoryService.getOrFallbackCategory(user, request.getCategoryId(), TransactionType.EXPENSE);
        RecurringExpense rec = new RecurringExpense();
        rec.setUser(user);
        rec.setDescription(request.getDescription().trim());
        rec.setAmount(request.getAmount().setScale(2, RoundingMode.HALF_UP));
        rec.setCategory(category);
        rec.setPaymentMethod(request.getPaymentMethod());
        rec.setFrequency(request.getFrequency());
        rec.setStartDate(request.getStartDate());
        rec.setNextPaymentDate(request.getNextPaymentDate() != null ? request.getNextPaymentDate() : request.getStartDate());
        rec.setActive(true);

        RecurringExpense saved = recurringExpenseRepository.save(rec);
        return toDto(saved, LocalDate.now());
    }

    @Transactional
    public RecurringExpenseDto updateRecurring(User user, Long recurringId, RecurringExpenseRequest request) {
        RecurringExpense rec = recurringExpenseRepository.findByIdAndUserId(recurringId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recurring expense not found."));
        Category category = categoryService.getOrFallbackCategory(user, request.getCategoryId(), TransactionType.EXPENSE);

        rec.setDescription(request.getDescription().trim());
        rec.setAmount(request.getAmount().setScale(2, RoundingMode.HALF_UP));
        rec.setCategory(category);
        rec.setPaymentMethod(request.getPaymentMethod());
        rec.setFrequency(request.getFrequency());
        rec.setStartDate(request.getStartDate());
        if (request.getNextPaymentDate() != null) {
            rec.setNextPaymentDate(request.getNextPaymentDate());
        }

        RecurringExpense saved = recurringExpenseRepository.save(rec);
        return toDto(saved, LocalDate.now());
    }

    @Transactional
    public RecurringExpenseDto toggleActive(User user, Long recurringId) {
        RecurringExpense rec = recurringExpenseRepository.findByIdAndUserId(recurringId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recurring expense not found."));
        rec.setActive(!rec.isActive());
        RecurringExpense saved = recurringExpenseRepository.save(rec);
        return toDto(saved, LocalDate.now());
    }

    @Transactional
    public void deleteRecurring(User user, Long recurringId) {
        RecurringExpense rec = recurringExpenseRepository.findByIdAndUserId(recurringId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recurring expense not found."));
        recurringExpenseRepository.delete(rec);
    }

    /**
     * Marks the current month's cycle of a recurring payment as cleared/paid.
     * - Only when cleared is it recorded as an expense transaction (dated today, in the current month)
     *   and deducted from monthly budget, daily spending limit, reports, dashboard, and monthly income.
     * - Once cleared in the current month, it cannot be cleared again until the 1st of next month.
     */
    @Transactional
    public RecurringExpenseDto markCleared(User user, Long recurringId) {
        RecurringExpense rec = recurringExpenseRepository.findByIdAndUserId(recurringId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recurring expense not found."));

        LocalDate today = LocalDate.now();
        YearMonth currentYm = YearMonth.from(today);
        LocalDate firstOfNextMonth = currentYm.plusMonths(1).atDay(1);

        if (rec.getLastGeneratedDate() != null
                && YearMonth.from(rec.getLastGeneratedDate()).equals(currentYm)) {
            throw new BusinessValidationException(
                    "'" + rec.getDescription() + "' is already cleared for " + currentYm
                    + ". It can be cleared again on " + firstOfNextMonth + ".");
        }

        boolean alreadyExistsToday = transactionRepository
                .existsByRecurringExpenseIdAndTransactionDate(rec.getId(), today);

        if (!alreadyExistsToday) {
            Expense legacy = new Expense(
                    rec.getDescription().length() > 100 ? rec.getDescription().substring(0, 100) : rec.getDescription(),
                    rec.getAmount().doubleValue(),
                    rec.getUser(),
                    today.toString()
            );
            Expense savedLegacy = expenseRepository.save(legacy);

            Transaction tx = new Transaction();
            tx.setUser(rec.getUser());
            tx.setType(TransactionType.EXPENSE);
            tx.setDescription(rec.getDescription());
            tx.setAmount(rec.getAmount().setScale(2, RoundingMode.HALF_UP));
            tx.setCategory(rec.getCategory());
            tx.setPaymentMethod(rec.getPaymentMethod());
            tx.setTransactionDate(today);
            tx.setRecurringExpense(rec);
            tx.setLegacyExpenseId(savedLegacy.getId());
            transactionRepository.save(tx);

            String symbol = validationService.extractCurrencySymbol(rec.getUser().getCurrency());
            notificationService.createIfAbsent(
                    rec.getUser(),
                    "Recurring Payment Cleared",
                    "Cleared '" + rec.getDescription() + "' (" + symbol + rec.getAmount() + ") for " + currentYm + ".",
                    NotificationType.RECURRING_GENERATED,
                    NotificationSeverity.SUCCESS,
                    "REC:" + rec.getId() + ":" + currentYm
            );
            budgetAndDailyLimitService.evaluateAlertsAfterExpense(rec.getUser(), today);
        }

        rec.setLastGeneratedDate(today);
        LocalDate advanced = advanceDate(rec.getNextPaymentDate(), rec.getFrequency());
        if (advanced.isBefore(firstOfNextMonth)) {
            advanced = firstOfNextMonth;
        }
        rec.setNextPaymentDate(advanced);
        RecurringExpense saved = recurringExpenseRepository.save(rec);
        return toDto(saved, today);
    }

    /**
     * Checks all active recurring rules that are past due without being cleared and sends
     * overdue reminder notifications. Does NOT auto-create expense transactions.
     */
    @Transactional
    public int notifyOverdueRecurringExpenses() {
        LocalDate today = LocalDate.now();
        List<RecurringExpense> overdueList = recurringExpenseRepository
                .findByActiveTrueAndNextPaymentDateLessThanEqual(today.minusDays(1));
        int notified = 0;
        for (RecurringExpense rec : overdueList) {
            String symbol = validationService.extractCurrencySymbol(rec.getUser().getCurrency());
            notificationService.createIfAbsent(
                    rec.getUser(),
                    "Recurring Payment Overdue",
                    "'" + rec.getDescription() + "' (" + symbol + rec.getAmount()
                            + ") was due on " + rec.getNextPaymentDate()
                            + " and has not been marked cleared yet.",
                    NotificationType.RECURRING_OVERDUE,
                    NotificationSeverity.WARNING,
                    "REC_OVERDUE:" + rec.getId() + ":" + rec.getNextPaymentDate()
            );
            notified++;
        }
        return notified;
    }

    @Transactional
    public int processDueRecurringExpenses() {
        return notifyOverdueRecurringExpenses();
    }

    @Transactional
    public int processDueForUser(User user) {
        LocalDate today = LocalDate.now();
        List<RecurringExpense> dueList = recurringExpenseRepository
                .findByUserIdAndActiveTrueAndNextPaymentDateLessThanEqual(user.getId(), today.minusDays(1));
        int notified = 0;
        for (RecurringExpense rec : dueList) {
            String symbol = validationService.extractCurrencySymbol(rec.getUser().getCurrency());
            notificationService.createIfAbsent(
                    rec.getUser(),
                    "Recurring Payment Overdue",
                    "'" + rec.getDescription() + "' (" + symbol + rec.getAmount()
                            + ") was due on " + rec.getNextPaymentDate()
                            + " and has not been marked cleared yet.",
                    NotificationType.RECURRING_OVERDUE,
                    NotificationSeverity.WARNING,
                    "REC_OVERDUE:" + rec.getId() + ":" + rec.getNextPaymentDate()
            );
            notified++;
        }
        return notified;
    }

    public LocalDate advanceDate(LocalDate date, RecurringFrequency frequency) {
        return switch (frequency) {
            case DAILY -> date.plusDays(1);
            case WEEKLY -> date.plusWeeks(1);
            case MONTHLY -> date.plusMonths(1);
            case YEARLY -> date.plusYears(1);
        };
    }

    private BigDecimal toMonthlyEquivalent(BigDecimal amount, RecurringFrequency freq) {
        return switch (freq) {
            case DAILY -> amount.multiply(BigDecimal.valueOf(30));
            case WEEKLY -> amount.multiply(BigDecimal.valueOf(4.33));
            case MONTHLY -> amount;
            case YEARLY -> amount.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
        };
    }

    private RecurringExpenseDto toDto(RecurringExpense r, LocalDate today) {
        YearMonth currentYm = YearMonth.from(today);
        boolean clearedThisMonth = r.getLastGeneratedDate() != null
                && YearMonth.from(r.getLastGeneratedDate()).equals(currentYm);
        boolean overdue = r.isActive() && !clearedThisMonth && r.getNextPaymentDate().isBefore(today);
        boolean dueToday = r.isActive() && !clearedThisMonth && r.getNextPaymentDate().isEqual(today);
        LocalDate nextClearAvailableDate = clearedThisMonth ? currentYm.plusMonths(1).atDay(1) : null;
        return new RecurringExpenseDto(
                r.getId(),
                r.getDescription(),
                r.getAmount().setScale(2, RoundingMode.HALF_UP),
                r.getCategory() != null ? r.getCategory().getId() : null,
                r.getCategory() != null ? r.getCategory().getName() : "Uncategorized",
                r.getPaymentMethod(),
                r.getPaymentMethod().getDisplayName(),
                r.getFrequency(),
                r.getStartDate(),
                r.getNextPaymentDate(),
                r.getLastGeneratedDate(),
                r.isActive(),
                overdue,
                dueToday,
                clearedThisMonth,
                nextClearAvailableDate
        );
    }
}
