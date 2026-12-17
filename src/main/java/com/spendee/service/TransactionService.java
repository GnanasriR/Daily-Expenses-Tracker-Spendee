package com.spendee.service;

import com.spendee.dto.TransactionDto;
import com.spendee.dto.TransactionPageResponse;
import com.spendee.dto.TransactionRequest;
import com.spendee.exception.BusinessValidationException;
import com.spendee.exception.ResourceNotFoundException;
import com.spendee.model.*;
import com.spendee.repository.ExpenseRepository;
import com.spendee.repository.TransactionRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final ExpenseRepository expenseRepository;
    private final CategoryService categoryService;
    private final LegacyExpenseSyncService legacyExpenseSyncService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final ValidationService validationService;

    public TransactionService(
            TransactionRepository transactionRepository,
            ExpenseRepository expenseRepository,
            CategoryService categoryService,
            LegacyExpenseSyncService legacyExpenseSyncService,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            ValidationService validationService) {
        this.transactionRepository = transactionRepository;
        this.expenseRepository = expenseRepository;
        this.categoryService = categoryService;
        this.legacyExpenseSyncService = legacyExpenseSyncService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.validationService = validationService;
    }

    @Transactional
    public TransactionPageResponse searchTransactions(
            User user,
            String search,
            TransactionType type,
            Long categoryId,
            PaymentMethod paymentMethod,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String sortBy,
            String sortDir,
            int page,
            int size) {
        legacyExpenseSyncService.syncForUser(user);

        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new BusinessValidationException("Start date cannot be after end date.");
        }
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            throw new BusinessValidationException("Minimum amount cannot exceed maximum amount.");
        }

        Specification<Transaction> spec = buildSpecification(
                user.getId(), search, type, categoryId, paymentMethod, startDate, endDate, minAmount, maxAmount);

        String sortField = "amount".equalsIgnoreCase(sortBy) ? "amount" : "transactionDate";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, sortField).and(Sort.by(Sort.Direction.DESC, "id"));

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, sort);

        Page<Transaction> result = transactionRepository.findAll(spec, pageable);
        List<Transaction> allFiltered = transactionRepository.findAll(spec);

        BigDecimal filteredIncome = BigDecimal.ZERO;
        BigDecimal filteredExpense = BigDecimal.ZERO;
        for (Transaction tx : allFiltered) {
            if (tx.getType() == TransactionType.INCOME) {
                filteredIncome = filteredIncome.add(tx.getAmount());
            } else {
                filteredExpense = filteredExpense.add(tx.getAmount());
            }
        }

        List<TransactionDto> dtos = result.getContent().stream().map(this::toDto).toList();
        return new TransactionPageResponse(
                dtos,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                filteredIncome.setScale(2, RoundingMode.HALF_UP),
                filteredExpense.setScale(2, RoundingMode.HALF_UP),
                validationService.extractCurrencySymbol(user.getCurrency())
        );
    }

    @Transactional
    public TransactionDto createTransaction(User user, TransactionRequest request) {
        legacyExpenseSyncService.syncForUser(user);
        Category category = categoryService.getOrFallbackCategory(user, request.getCategoryId(), request.getType());

        Transaction tx = new Transaction();
        tx.setUser(user);
        tx.setType(request.getType());
        tx.setDescription(request.getDescription().trim());
        tx.setAmount(request.getAmount().setScale(2, RoundingMode.HALF_UP));
        tx.setCategory(category);
        tx.setPaymentMethod(request.getPaymentMethod());
        tx.setTransactionDate(request.getTransactionDate());

        Transaction saved = transactionRepository.save(tx);
        if (saved.getType() == TransactionType.EXPENSE) {
            Expense legacy = new Expense(
                    saved.getDescription().length() > 100 ? saved.getDescription().substring(0, 100) : saved.getDescription(),
                    saved.getAmount().doubleValue(),
                    user,
                    saved.getTransactionDate().toString()
            );
            Expense savedLegacy = expenseRepository.save(legacy);
            saved.setLegacyExpenseId(savedLegacy.getId());
            saved = transactionRepository.save(saved);

            budgetAndDailyLimitService.evaluateAlertsAfterExpense(user, saved.getTransactionDate());
        }
        return toDto(saved);
    }

    @Transactional
    public TransactionDto updateTransaction(User user, Long transactionId, TransactionRequest request) {
        Transaction tx = transactionRepository.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found."));

        Category category = categoryService.getOrFallbackCategory(user, request.getCategoryId(), request.getType());
        tx.setType(request.getType());
        tx.setDescription(request.getDescription().trim());
        tx.setAmount(request.getAmount().setScale(2, RoundingMode.HALF_UP));
        tx.setCategory(category);
        tx.setPaymentMethod(request.getPaymentMethod());
        tx.setTransactionDate(request.getTransactionDate());

        Transaction saved = transactionRepository.save(tx);

        if (saved.getLegacyExpenseId() != null) {
            expenseRepository.findById(saved.getLegacyExpenseId()).ifPresent(legacy -> {
                if (saved.getType() == TransactionType.EXPENSE) {
                    legacy.setName(saved.getDescription().length() > 100 ? saved.getDescription().substring(0, 100) : saved.getDescription());
                    legacy.setAmount(saved.getAmount().doubleValue());
                    legacy.setDate(saved.getTransactionDate().toString());
                    expenseRepository.save(legacy);
                } else {
                    expenseRepository.delete(legacy);
                    saved.setLegacyExpenseId(null);
                    transactionRepository.save(saved);
                }
            });
        }

        if (saved.getType() == TransactionType.EXPENSE) {
            budgetAndDailyLimitService.evaluateAlertsAfterExpense(user, saved.getTransactionDate());
        }
        return toDto(saved);
    }

    @Transactional
    public void deleteTransaction(User user, Long transactionId) {
        Transaction tx = transactionRepository.findByIdAndUserId(transactionId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found."));

        Integer legacyId = tx.getLegacyExpenseId();
        transactionRepository.delete(tx);
        if (legacyId != null) {
            expenseRepository.findById(legacyId).ifPresent(expenseRepository::delete);
        }
    }

    @Transactional(readOnly = true)
    public List<TransactionDto> getRecentTransactions(User user, int limit) {
        Pageable pageable = PageRequest.of(0, Math.max(1, limit));
        return transactionRepository.findByUserIdOrderByTransactionDateDescIdDesc(user.getId(), pageable)
                .getContent().stream().map(this::toDto).toList();
    }

    public TransactionDto toDto(Transaction tx) {
        return new TransactionDto(
                tx.getId(),
                tx.getType(),
                tx.getDescription(),
                tx.getAmount().setScale(2, RoundingMode.HALF_UP),
                tx.getCategory() != null ? tx.getCategory().getId() : null,
                tx.getCategory() != null ? tx.getCategory().getName() : "Uncategorized",
                tx.getCategory() != null ? tx.getCategory().getColor() : "#145374",
                tx.getPaymentMethod(),
                tx.getPaymentMethod().getDisplayName(),
                tx.getTransactionDate(),
                tx.getRecurringExpense() != null
        );
    }

    private Specification<Transaction> buildSpecification(
            Integer userId,
            String search,
            TransactionType type,
            Long categoryId,
            PaymentMethod paymentMethod,
            LocalDate startDate,
            LocalDate endDate,
            BigDecimal minAmount,
            BigDecimal maxAmount) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("user").get("id"), userId));

            if (search != null && !search.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("description")), "%" + search.trim().toLowerCase() + "%"));
            }
            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (paymentMethod != null) {
                predicates.add(cb.equal(root.get("paymentMethod"), paymentMethod));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("transactionDate"), endDate));
            }
            if (minAmount != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), minAmount));
            }
            if (maxAmount != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("amount"), maxAmount));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
