package com.spendee.service;

import com.spendee.dto.*;
import com.spendee.model.TransactionType;
import com.spendee.model.User;
import com.spendee.repository.ExpenseRepository;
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
public class DashboardService {

    private final ExpenseRepository expenseRepository;
    private final TransactionRepository transactionRepository;
    private final LegacyExpenseSyncService legacyExpenseSyncService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final AnalyticsService analyticsService;
    private final TransactionService transactionService;
    private final RecurringExpenseService recurringExpenseService;
    private final SavingsGoalService savingsGoalService;
    private final MonthlySavingsService monthlySavingsService;
    private final ValidationService validationService;

    public DashboardService(
            ExpenseRepository expenseRepository,
            TransactionRepository transactionRepository,
            LegacyExpenseSyncService legacyExpenseSyncService,
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            AnalyticsService analyticsService,
            TransactionService transactionService,
            RecurringExpenseService recurringExpenseService,
            SavingsGoalService savingsGoalService,
            MonthlySavingsService monthlySavingsService,
            ValidationService validationService) {
        this.expenseRepository = expenseRepository;
        this.transactionRepository = transactionRepository;
        this.legacyExpenseSyncService = legacyExpenseSyncService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.analyticsService = analyticsService;
        this.transactionService = transactionService;
        this.recurringExpenseService = recurringExpenseService;
        this.savingsGoalService = savingsGoalService;
        this.monthlySavingsService = monthlySavingsService;
        this.validationService = validationService;
    }

    @Transactional
    public DashboardViewModel buildDashboard(User user) {
        legacyExpenseSyncService.syncForUser(user);
        recurringExpenseService.processDueForUser(user);
        monthlySavingsService.processPendingMonthClosures(user);

        YearMonth currentYm = YearMonth.now();
        String monthPrefix = currentYm.toString();
        LocalDate monthStart = currentYm.atDay(1);
        LocalDate monthEnd = currentYm.atEndOfMonth();

        AnalyticsResponse analytics = analyticsService.getAnalytics(user, monthPrefix);
        BudgetSummaryResponse budgetSummary = budgetAndDailyLimitService.getBudgetSummary(user, monthPrefix);
        RecurringExpenseDto.RecurringSummaryResponse recurringSummary = recurringExpenseService.getSummary(user);
        List<SavingsGoalDto> goals = savingsGoalService.getGoals(user);
        MonthlySavingsDto.SavingsSummaryResponse savingsSummary = monthlySavingsService.getSummary(user);
        MonthlySavingsDto.MonthlyDeductionBreakdown breakdown = savingsSummary.currentMonth();

        List<String> labels = new ArrayList<>();
        List<Double> amounts = new ArrayList<>();
        for (AnalyticsResponse.CategoryBreakdownItem item : analytics.categoryBreakdown()) {
            labels.add(item.categoryName());
            amounts.add(item.amount().doubleValue());
        }

        // Preserve legacy item-level fallback when all expenses are uncategorized legacy rows
        if (labels.isEmpty()) {
            List<Object[]> grouped = expenseRepository.sumGroupedByNameForMonth(user.getId(), monthPrefix);
            for (Object[] row : grouped) {
                labels.add((String) row[0]);
                amounts.add(((Number) row[1]).doubleValue());
            }
        }

        double monthSpent = breakdown.totalDeductions().doubleValue();
        double incomeVal = breakdown.income().doubleValue();
        Double savingsPct = incomeVal > 0 ? analytics.savingsPct().doubleValue() : null;
        Double monthlySavingsAmount = incomeVal > 0 ? breakdown.rolloverEligible().doubleValue() : null;

        BigDecimal allLoggedIncome = transactionRepository.sumAllAmountByUserAndType(user.getId(), TransactionType.INCOME)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalIncome = allLoggedIncome.compareTo(BigDecimal.ZERO) > 0
                ? allLoggedIncome
                : breakdown.income();
        BigDecimal allLoggedExpenses = transactionRepository.sumAllAmountByUserAndType(user.getId(), TransactionType.EXPENSE)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal allContributions = monthlySavingsService.sumAllSavingsContributions(user.getId());
        BigDecimal allSplits = monthlySavingsService.sumAllSplitExpenses(user.getId());
        BigDecimal totalExpenses = allLoggedExpenses.add(allContributions).add(allSplits)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal currentBalance = totalIncome.subtract(totalExpenses).setScale(2, RoundingMode.HALF_UP);

        // Current-month recent transactions (up to 6)
        List<TransactionDto> recentTransactions = transactionRepository
                .findByUserIdAndTransactionDateBetweenOrderByTransactionDateDescIdDesc(user.getId(), monthStart, monthEnd)
                .stream()
                .limit(6)
                .map(transactionService::toDto)
                .toList();

        List<RecurringExpenseDto> upcomingRecurring = recurringSummary.upcoming().stream().limit(5).toList();
        List<SavingsGoalDto> topGoals = goals.stream().limit(4).toList();

        return new DashboardViewModel(
                labels,
                amounts,
                monthSpent,
                incomeVal,
                savingsPct,
                monthlySavingsAmount,
                validationService.extractCurrencySymbol(user.getCurrency()),
                totalIncome,
                totalExpenses,
                currentBalance,
                budgetSummary.overallBudget(),
                budgetSummary.dailyLimit(),
                recentTransactions,
                upcomingRecurring,
                topGoals,
                analytics.monthlyTrend(),
                analytics.categoryBreakdown(),
                savingsSummary.totalSavings(),
                breakdown,
                savingsSummary.history().stream().limit(6).toList()
        );
    }
}
