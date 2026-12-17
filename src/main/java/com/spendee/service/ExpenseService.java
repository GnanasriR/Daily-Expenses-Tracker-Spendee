package com.spendee.service;

import com.spendee.dto.ActionFeedback;
import com.spendee.dto.IndexViewModel;
import com.spendee.model.*;
import com.spendee.repository.ExpenseRepository;
import com.spendee.repository.TransactionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class ExpenseService {

    private static final DateTimeFormatter DISPLAY_DATE_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, MMMM dd, yyyy", Locale.ENGLISH);

    private final ExpenseRepository expenseRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;
    private final LegacyExpenseSyncService legacyExpenseSyncService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final ValidationService validationService;

    public ExpenseService(
            ExpenseRepository expenseRepository,
            TransactionRepository transactionRepository,
            CategoryService categoryService,
            LegacyExpenseSyncService legacyExpenseSyncService,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            ValidationService validationService) {
        this.expenseRepository = expenseRepository;
        this.transactionRepository = transactionRepository;
        this.categoryService = categoryService;
        this.legacyExpenseSyncService = legacyExpenseSyncService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.validationService = validationService;
    }

    @Transactional
    public IndexViewModel getIndexView(Optional<User> currentUserOpt) {
        LocalDate today = LocalDate.now();
        String todayStr = today.toString();

        if (currentUserOpt.isEmpty()) {
            return new IndexViewModel(
                    Collections.emptyList(),
                    0.0,
                    0.0,
                    today.format(DISPLAY_DATE_FORMAT),
                    null,
                    "₹"
            );
        }

        User user = currentUserOpt.get();
        legacyExpenseSyncService.syncForUser(user);

        List<Expense> todaysExpenses = expenseRepository.findByOwnerIdAndDateOrderByIdDesc(user.getId(), todayStr);
        double totalAmount = expenseRepository.sumAmountByOwnerId(user.getId());
        double totalToday = expenseRepository.sumAmountByOwnerIdAndDate(user.getId(), todayStr);
        String currencySymbol = validationService.extractCurrencySymbol(user.getCurrency());

        return new IndexViewModel(
                todaysExpenses,
                totalAmount,
                totalToday,
                today.format(DISPLAY_DATE_FORMAT),
                user.getSavingsGoal(),
                currencySymbol
        );
    }

    @Transactional
    public ActionFeedback addExpense(User user, String expenseName, String expenseAmount) {
        return addExpense(user, expenseName, expenseAmount, null, PaymentMethod.CASH);
    }

    @Transactional
    public ActionFeedback addExpense(
            User user,
            String expenseName,
            String expenseAmount,
            Long categoryId,
            PaymentMethod paymentMethod) {
        String trimmedName = expenseName == null ? "" : expenseName.trim();
        String trimmedAmount = expenseAmount == null ? "" : expenseAmount.trim();

        if (trimmedName.isEmpty() || trimmedAmount.isEmpty()) {
            return ActionFeedback.error("danger", "Expense name and amount are required.");
        }
        if (trimmedName.length() > 100) {
            return ActionFeedback.error("danger", "Expense name must be 100 characters or fewer.");
        }

        try {
            BigDecimal amount = new BigDecimal(trimmedAmount).setScale(2, RoundingMode.HALF_UP);
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                return ActionFeedback.error("danger", "Amount must be positive.");
            }
            LocalDate today = LocalDate.now();
            Expense savedLegacy = expenseRepository.save(new Expense(trimmedName, amount.doubleValue(), user, today.toString()));

            Category category = categoryService.getOrFallbackCategory(user, categoryId, TransactionType.EXPENSE);
            Transaction tx = new Transaction();
            tx.setUser(user);
            tx.setType(TransactionType.EXPENSE);
            tx.setDescription(trimmedName);
            tx.setAmount(amount);
            tx.setCategory(category);
            tx.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.CASH);
            tx.setTransactionDate(today);
            tx.setLegacyExpenseId(savedLegacy.getId());
            transactionRepository.save(tx);

            budgetAndDailyLimitService.evaluateAlertsAfterExpense(user, today);
            return ActionFeedback.ok("success", "Expense added successfully!");
        } catch (NumberFormatException e) {
            return ActionFeedback.error("danger", "Invalid amount. Please enter a number.");
        }
    }

    @Transactional
    public ActionFeedback deleteExpense(User user, Integer expenseId) {
        Expense expense = expenseRepository.findById(expenseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        if (!expense.getOwner().getId().equals(user.getId())) {
            return ActionFeedback.error("danger", "You are not authorized to delete this expense.");
        }

        transactionRepository.findByLegacyExpenseId(expenseId).ifPresent(transactionRepository::delete);
        expenseRepository.delete(expense);
        return ActionFeedback.ok("success", "Expense deleted successfully!");
    }
}
