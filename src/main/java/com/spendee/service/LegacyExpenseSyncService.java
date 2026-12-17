package com.spendee.service;

import com.spendee.model.*;
import com.spendee.repository.ExpenseRepository;
import com.spendee.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Keeps legacy Expense table records synchronized into the normalized Transaction table
 * so existing quick-add flows and historical MySQL data work seamlessly across all modules.
 */
@Service
public class LegacyExpenseSyncService {

    private final ExpenseRepository expenseRepository;
    private final TransactionRepository transactionRepository;
    private final CategoryService categoryService;

    public LegacyExpenseSyncService(
            ExpenseRepository expenseRepository,
            TransactionRepository transactionRepository,
            CategoryService categoryService) {
        this.expenseRepository = expenseRepository;
        this.transactionRepository = transactionRepository;
        this.categoryService = categoryService;
    }

    @Transactional
    public void syncForUser(User user) {
        List<Expense> legacyExpenses = expenseRepository.findByOwnerIdOrderByIdAsc(user.getId());
        if (legacyExpenses.isEmpty()) {
            return;
        }
        Category defaultCategory = categoryService.getOrFallbackCategory(user, null, TransactionType.EXPENSE);
        for (Expense exp : legacyExpenses) {
            if (transactionRepository.findByLegacyExpenseId(exp.getId()).isEmpty()) {
                Transaction tx = new Transaction();
                tx.setUser(user);
                tx.setType(TransactionType.EXPENSE);
                tx.setDescription(exp.getName());
                tx.setAmount(BigDecimal.valueOf(exp.getAmount()).setScale(2, RoundingMode.HALF_UP));
                tx.setCategory(defaultCategory);
                tx.setPaymentMethod(PaymentMethod.CASH);
                tx.setTransactionDate(parseDateSafe(exp.getDate()));
                tx.setLegacyExpenseId(exp.getId());
                transactionRepository.save(tx);
            }
        }
    }

    private LocalDate parseDateSafe(String dateStr) {
        try {
            return LocalDate.parse(dateStr);
        } catch (Exception e) {
            return LocalDate.now();
        }
    }
}
