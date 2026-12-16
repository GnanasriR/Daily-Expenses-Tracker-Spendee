package com.spendee.service;

import com.spendee.dto.ActionFeedback;
import com.spendee.dto.IndexViewModel;
import com.spendee.model.Expense;
import com.spendee.model.User;
import com.spendee.repository.ExpenseRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
    private final ValidationService validationService;

    public ExpenseService(ExpenseRepository expenseRepository, ValidationService validationService) {
        this.expenseRepository = expenseRepository;
        this.validationService = validationService;
    }

    @Transactional(readOnly = true)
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
        String trimmedName = expenseName == null ? "" : expenseName.trim();
        String trimmedAmount = expenseAmount == null ? "" : expenseAmount.trim();

        if (trimmedName.isEmpty() || trimmedAmount.isEmpty()) {
            return ActionFeedback.error("danger", "Expense name and amount are required.");
        }
        if (trimmedName.length() > 100) {
            return ActionFeedback.error("danger", "Expense name must be 100 characters or fewer.");
        }

        try {
            double amount = Double.parseDouble(trimmedAmount);
            if (!Double.isFinite(amount) || amount <= 0) {
                return ActionFeedback.error("danger", "Amount must be positive.");
            }
            expenseRepository.save(new Expense(trimmedName, amount, user, LocalDate.now().toString()));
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

        expenseRepository.delete(expense);
        return ActionFeedback.ok("success", "Expense deleted successfully!");
    }
}
