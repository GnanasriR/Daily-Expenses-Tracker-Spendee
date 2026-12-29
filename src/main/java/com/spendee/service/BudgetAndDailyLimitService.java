package com.spendee.service;

import com.spendee.dto.BudgetDto;
import com.spendee.dto.BudgetRequest;
import com.spendee.dto.BudgetSummaryResponse;
import com.spendee.dto.DailyLimitResponse;
import com.spendee.exception.BusinessValidationException;
import com.spendee.exception.ResourceNotFoundException;
import com.spendee.model.*;
import com.spendee.repository.BudgetRepository;
import com.spendee.repository.CategoryRepository;
import com.spendee.repository.ExpenseSplitRepository;
import com.spendee.repository.SavingsContributionRepository;
import com.spendee.repository.TransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class BudgetAndDailyLimitService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigDecimal THRESHOLD_80 = new BigDecimal("80.00");
    private static final BigDecimal THRESHOLD_90 = new BigDecimal("90.00");
    private static final BigDecimal THRESHOLD_100 = new BigDecimal("100.00");

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final SavingsContributionRepository contributionRepository;
    private final ExpenseSplitRepository splitRepository;
    private final LegacyExpenseSyncService legacyExpenseSyncService;
    private final NotificationService notificationService;
    private final ValidationService validationService;

    public BudgetAndDailyLimitService(
            BudgetRepository budgetRepository,
            CategoryRepository categoryRepository,
            TransactionRepository transactionRepository,
            SavingsContributionRepository contributionRepository,
            ExpenseSplitRepository splitRepository,
            LegacyExpenseSyncService legacyExpenseSyncService,
            NotificationService notificationService,
            ValidationService validationService) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.transactionRepository = transactionRepository;
        this.contributionRepository = contributionRepository;
        this.splitRepository = splitRepository;
        this.legacyExpenseSyncService = legacyExpenseSyncService;
        this.notificationService = notificationService;
        this.validationService = validationService;
    }

    private BigDecimal sumMonthlyOutflows(Integer userId, LocalDate start, LocalDate end) {
        BigDecimal txExpense = transactionRepository.sumAmountByUserAndTypeBetween(
                userId, TransactionType.EXPENSE, start, end);
        BigDecimal contributions = contributionRepository.sumAmountByUserBetween(userId, start, end);
        BigDecimal splits = splitRepository.sumUserShareBetween(userId, start, end);
        return txExpense.add(contributions).add(splits).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal sumDailyOutflows(Integer userId, LocalDate date) {
        return sumMonthlyOutflows(userId, date, date);
    }

    @Transactional
    public BudgetDto saveOrUpdateBudget(User user, BudgetRequest request) {
        String month = resolveMonth(request.getBudgetMonth());
        BigDecimal amount = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        Category category = null;
        Optional<Budget> existing;
        if (request.getCategoryId() != null) {
            category = categoryRepository.findByIdAndUserId(request.getCategoryId(), user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Category not found."));
            if (category.getType() != TransactionType.EXPENSE) {
                throw new BusinessValidationException("Budgets can only be set for expense categories.");
            }
            existing = budgetRepository.findByUserIdAndBudgetMonthAndCategoryId(user.getId(), month, category.getId());
        } else {
            existing = budgetRepository.findByUserIdAndBudgetMonthAndCategoryIsNull(user.getId(), month);
        }

        Budget budget = existing.orElseGet(Budget::new);
        budget.setUser(user);
        budget.setCategory(category);
        budget.setBudgetMonth(month);
        budget.setAmount(amount);
        // Reset alert flags when budget amount changes so new thresholds are evaluated accurately
        budget.setAlert80Sent(false);
        budget.setAlert90Sent(false);
        budget.setAlert100Sent(false);

        Budget saved = budgetRepository.save(budget);
        evaluateBudgetAlerts(user, month);
        return toDto(saved, month);
    }

    @Transactional
    public void deleteBudget(User user, Long budgetId) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Budget not found."));
        budgetRepository.delete(budget);
    }

    @Transactional
    public BudgetSummaryResponse getBudgetSummary(User user, String monthParam) {
        legacyExpenseSyncService.syncForUser(user);
        String month = resolveMonth(monthParam);
        YearMonth ym = YearMonth.parse(month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<Budget> budgets = budgetRepository.findByUserIdAndBudgetMonthWithCategory(user.getId(), month);
        BudgetDto overallBudget = null;
        List<BudgetDto> categoryBudgets = new ArrayList<>();
        List<BudgetDto> exceededBudgets = new ArrayList<>();
        List<String> alerts = new ArrayList<>();
        BigDecimal totalCategoryBudgeted = BigDecimal.ZERO;

        for (Budget b : budgets) {
            BudgetDto dto = toDto(b, month);
            if (dto.overall()) {
                overallBudget = dto;
            } else {
                categoryBudgets.add(dto);
                totalCategoryBudgeted = totalCategoryBudgeted.add(dto.budgetAmount());
            }
            if (dto.exceeded()) {
                exceededBudgets.add(dto);
            }
            if (!"OK".equals(dto.alertLevel())) {
                String label = dto.overall() ? "Overall Monthly Budget" : dto.categoryName();
                alerts.add(label + " is at " + dto.utilizationPct().setScale(1, RoundingMode.HALF_UP) + "% (" + dto.alertLevel() + ").");
            }
        }

        BigDecimal totalSpent = sumMonthlyOutflows(user.getId(), start, end);
        DailyLimitResponse dailyLimit = calculateDailyLimit(user);
        String currencySymbol = validationService.extractCurrencySymbol(user.getCurrency());

        return new BudgetSummaryResponse(
                month,
                overallBudget,
                categoryBudgets,
                exceededBudgets,
                alerts,
                dailyLimit,
                totalCategoryBudgeted.setScale(2, RoundingMode.HALF_UP),
                totalSpent.setScale(2, RoundingMode.HALF_UP),
                currencySymbol
        );
    }

    @Transactional(readOnly = true)
    public DailyLimitResponse calculateDailyLimit(User user) {
        LocalDate today = LocalDate.now();
        YearMonth ym = YearMonth.from(today);
        String month = ym.toString();
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        String currencySymbol = validationService.extractCurrencySymbol(user.getCurrency());
        BigDecimal monthSpent = sumMonthlyOutflows(user.getId(), start, end);
        BigDecimal todaySpent = sumDailyOutflows(user.getId(), today);

        int remainingDays = Math.max(0, today.lengthOfMonth() - today.getDayOfMonth() + 1);
        Optional<Budget> overallOpt = budgetRepository.findByUserIdAndBudgetMonthAndCategoryIsNull(user.getId(), month);

        if (overallOpt.isEmpty()) {
            return new DailyLimitResponse(
                    false,
                    month,
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    monthSpent,
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    remainingDays,
                    BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP),
                    todaySpent,
                    false,
                    false,
                    "Set an overall monthly budget to unlock your daily spending limit.",
                    currencySymbol
            );
        }

        BigDecimal monthlyBudget = overallOpt.get().getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal remainingBudget = monthlyBudget.subtract(monthSpent).setScale(2, RoundingMode.HALF_UP);
        boolean negativeBudget = remainingBudget.compareTo(BigDecimal.ZERO) < 0;

        BigDecimal recommendedDailyLimit;
        if (remainingDays <= 0 || remainingBudget.compareTo(BigDecimal.ZERO) <= 0) {
            recommendedDailyLimit = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        } else {
            recommendedDailyLimit = remainingBudget.divide(BigDecimal.valueOf(remainingDays), 2, RoundingMode.HALF_UP);
        }

        boolean limitExceeded = (recommendedDailyLimit.compareTo(BigDecimal.ZERO) > 0 && todaySpent.compareTo(recommendedDailyLimit) > 0)
                || (remainingBudget.compareTo(BigDecimal.ZERO) <= 0 && todaySpent.compareTo(BigDecimal.ZERO) > 0);

        String statusMessage;
        if (negativeBudget) {
            statusMessage = "Monthly budget exceeded by " + currencySymbol + remainingBudget.abs()
                    + ". Pause non-essential spending for the rest of the month.";
        } else if (remainingBudget.compareTo(BigDecimal.ZERO) == 0) {
            statusMessage = "Monthly budget fully used. Recommended daily limit is " + currencySymbol + "0.00.";
        } else if (limitExceeded) {
            statusMessage = "Today's spending (" + currencySymbol + todaySpent + ") exceeds your recommended daily limit ("
                    + currencySymbol + recommendedDailyLimit + ").";
        } else {
            statusMessage = "You can spend up to " + currencySymbol + recommendedDailyLimit
                    + " per day for the remaining " + remainingDays + " day(s).";
        }

        return new DailyLimitResponse(
                true,
                month,
                monthlyBudget,
                monthSpent,
                remainingBudget,
                remainingDays,
                recommendedDailyLimit,
                todaySpent,
                limitExceeded,
                negativeBudget,
                statusMessage,
                currencySymbol
        );
    }

    @Transactional
    public void evaluateAlertsAfterExpense(User user, LocalDate expenseDate) {
        String month = YearMonth.from(expenseDate).toString();
        evaluateBudgetAlerts(user, month);

        if (expenseDate.equals(LocalDate.now())) {
            DailyLimitResponse daily = calculateDailyLimit(user);
            if (daily.hasMonthlyBudget() && daily.limitExceeded()) {
                notificationService.createIfAbsent(
                        user,
                        "Daily Spending Limit Exceeded",
                        daily.statusMessage(),
                        NotificationType.DAILY_LIMIT_EXCEEDED,
                        NotificationSeverity.WARNING,
                        "DAILY_LIMIT:" + LocalDate.now()
                );
            }
        }
    }

    @Transactional
    public void evaluateBudgetAlerts(User user, String month) {
        List<Budget> budgets = budgetRepository.findByUserIdAndBudgetMonthWithCategory(user.getId(), month);
        String currencySymbol = validationService.extractCurrencySymbol(user.getCurrency());
        for (Budget b : budgets) {
            BudgetDto dto = toDto(b, month);
            String label = dto.overall() ? "Overall Monthly Budget" : dto.categoryName() + " Budget";
            BigDecimal pct = dto.utilizationPct();

            if (pct.compareTo(THRESHOLD_100) >= 0 && !b.isAlert100Sent()) {
                boolean over = dto.exceeded();
                notificationService.createIfAbsent(
                        user,
                        over ? label + " Exceeded" : label + " Reached 100%",
                        label + " is at " + pct.setScale(1, RoundingMode.HALF_UP) + "% ("
                                + currencySymbol + dto.spentAmount() + " / " + currencySymbol + dto.budgetAmount() + ").",
                        over ? NotificationType.BUDGET_EXCEEDED : NotificationType.BUDGET_100,
                        NotificationSeverity.DANGER,
                        "BUDGET_100:" + b.getId() + ":" + month
                );
                b.setAlert100Sent(true);
                b.setAlert90Sent(true);
                b.setAlert80Sent(true);
                budgetRepository.save(b);
            } else if (pct.compareTo(THRESHOLD_90) >= 0 && !b.isAlert90Sent()) {
                notificationService.createIfAbsent(
                        user,
                        label + " Alert (90%)",
                        label + " has reached " + pct.setScale(1, RoundingMode.HALF_UP) + "% utilization.",
                        NotificationType.BUDGET_90,
                        NotificationSeverity.WARNING,
                        "BUDGET_90:" + b.getId() + ":" + month
                );
                b.setAlert90Sent(true);
                b.setAlert80Sent(true);
                budgetRepository.save(b);
            } else if (pct.compareTo(THRESHOLD_80) >= 0 && !b.isAlert80Sent()) {
                notificationService.createIfAbsent(
                        user,
                        label + " Alert (80%)",
                        label + " has reached " + pct.setScale(1, RoundingMode.HALF_UP) + "% utilization.",
                        NotificationType.BUDGET_80,
                        NotificationSeverity.WARNING,
                        "BUDGET_80:" + b.getId() + ":" + month
                );
                b.setAlert80Sent(true);
                budgetRepository.save(b);
            }
        }
    }

    private BudgetDto toDto(Budget b, String month) {
        YearMonth ym = YearMonth.parse(month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        BigDecimal spent;
        if (b.getCategory() == null) {
            spent = sumMonthlyOutflows(b.getUser().getId(), start, end);
        } else {
            spent = transactionRepository.sumExpenseByUserAndCategoryBetween(
                    b.getUser().getId(), b.getCategory().getId(), start, end);
        }
        spent = spent.setScale(2, RoundingMode.HALF_UP);
        BigDecimal budgetAmt = b.getAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal remaining = budgetAmt.subtract(spent).setScale(2, RoundingMode.HALF_UP);

        BigDecimal pct = budgetAmt.compareTo(BigDecimal.ZERO) > 0
                ? spent.multiply(HUNDRED).divide(budgetAmt, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        boolean exceeded = spent.compareTo(budgetAmt) > 0;
        String alertLevel;
        if (exceeded) {
            alertLevel = "EXCEEDED";
        } else if (pct.compareTo(THRESHOLD_100) >= 0) {
            alertLevel = "100%";
        } else if (pct.compareTo(THRESHOLD_90) >= 0) {
            alertLevel = "90%";
        } else if (pct.compareTo(THRESHOLD_80) >= 0) {
            alertLevel = "80%";
        } else {
            alertLevel = "OK";
        }

        return new BudgetDto(
                b.getId(),
                b.getCategory() != null ? b.getCategory().getId() : null,
                b.getCategory() != null ? b.getCategory().getName() : "Overall Monthly Budget",
                b.getCategory() != null ? b.getCategory().getColor() : "#10375c",
                b.getCategory() == null,
                b.getBudgetMonth(),
                budgetAmt,
                spent,
                remaining,
                pct,
                alertLevel,
                exceeded
        );
    }

    public String resolveMonth(String monthParam) {
        if (monthParam == null || monthParam.isBlank()) {
            return YearMonth.now().toString();
        }
        try {
            return YearMonth.parse(monthParam.trim()).toString();
        } catch (Exception e) {
            throw new BusinessValidationException("Invalid month format. Expected YYYY-MM.");
        }
    }
}
