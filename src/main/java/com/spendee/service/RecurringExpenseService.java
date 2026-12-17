package com.spendee.service;

import com.spendee.dto.RecurringExpenseDto;
import com.spendee.dto.RecurringExpenseDto.RecurringSummaryResponse;
import com.spendee.dto.RecurringExpenseRequest;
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

        return toDto(recurringExpenseRepository.save(rec), LocalDate.now());
    }

    @Transactional
    public RecurringExpenseDto toggleActive(User user, Long recurringId) {
        RecurringExpense rec = recurringExpenseRepository.findByIdAndUserId(recurringId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recurring expense not found."));
        rec.setActive(!rec.isActive());
        return toDto(recurringExpenseRepository.save(rec), LocalDate.now());
    }

    @Transactional
    public void deleteRecurring(User user, Long recurringId) {
        RecurringExpense rec = recurringExpenseRepository.findByIdAndUserId(recurringId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Recurring expense not found."));
        recurringExpenseRepository.delete(rec);
    }

    @Transactional
    public int processDueRecurringExpenses() {
        LocalDate today = LocalDate.now();
        List<RecurringExpense> dueList = recurringExpenseRepository.findByActiveTrueAndNextPaymentDateLessThanEqual(today);
        return processList(dueList, today);
    }

    @Transactional
    public int processDueForUser(User user) {
        LocalDate today = LocalDate.now();
        List<RecurringExpense> dueList = recurringExpenseRepository
                .findByUserIdAndActiveTrueAndNextPaymentDateLessThanEqual(user.getId(), today);
        return processList(dueList, today);
    }

    private int processList(List<RecurringExpense> dueList, LocalDate today) {
        int generatedCount = 0;
        for (RecurringExpense rec : dueList) {
            int guard = 0;
            while (rec.isActive() && !rec.getNextPaymentDate().isAfter(today) && guard < 366) {
                guard++;
                LocalDate dueDate = rec.getNextPaymentDate();

                boolean alreadyExists = transactionRepository.existsByRecurringExpenseIdAndTransactionDate(rec.getId(), dueDate)
                        || (rec.getLastGeneratedDate() != null && rec.getLastGeneratedDate().equals(dueDate));

                if (!alreadyExists) {
                    Expense legacy = new Expense(
                            rec.getDescription().length() > 100 ? rec.getDescription().substring(0, 100) : rec.getDescription(),
                            rec.getAmount().doubleValue(),
                            rec.getUser(),
                            dueDate.toString()
                    );
                    Expense savedLegacy = expenseRepository.save(legacy);

                    Transaction tx = new Transaction();
                    tx.setUser(rec.getUser());
                    tx.setType(TransactionType.EXPENSE);
                    tx.setDescription(rec.getDescription());
                    tx.setAmount(rec.getAmount().setScale(2, RoundingMode.HALF_UP));
                    tx.setCategory(rec.getCategory());
                    tx.setPaymentMethod(rec.getPaymentMethod());
                    tx.setTransactionDate(dueDate);
                    tx.setRecurringExpense(rec);
                    tx.setLegacyExpenseId(savedLegacy.getId());
                    transactionRepository.save(tx);

                    rec.setLastGeneratedDate(dueDate);
                    generatedCount++;

                    String symbol = validationService.extractCurrencySymbol(rec.getUser().getCurrency());
                    notificationService.createIfAbsent(
                            rec.getUser(),
                            "Recurring Expense Recorded",
                            "Auto-recorded '" + rec.getDescription() + "' (" + symbol + rec.getAmount() + ") for " + dueDate + ".",
                            NotificationType.RECURRING_GENERATED,
                            NotificationSeverity.INFO,
                            "REC:" + rec.getId() + ":" + dueDate
                    );
                    budgetAndDailyLimitService.evaluateAlertsAfterExpense(rec.getUser(), dueDate);
                }

                rec.setNextPaymentDate(advanceDate(dueDate, rec.getFrequency()));
            }
            recurringExpenseRepository.save(rec);
        }
        return generatedCount;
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
        boolean overdue = r.isActive() && r.getNextPaymentDate().isBefore(today);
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
                overdue
        );
    }
}
