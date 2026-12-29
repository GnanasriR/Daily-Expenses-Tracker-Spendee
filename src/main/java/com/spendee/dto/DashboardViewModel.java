package com.spendee.dto;

import java.math.BigDecimal;
import java.util.List;

public record DashboardViewModel(
        List<String> labels,
        List<Double> amounts,
        double monthSpent,
        double incomeVal,
        Double savingsPct,
        Double monthlySavingsAmount,
        String currencySymbol,
        BigDecimal totalIncome,
        BigDecimal totalExpenses,
        BigDecimal currentBalance,
        BudgetDto overallBudget,
        DailyLimitResponse dailyLimit,
        List<TransactionDto> recentTransactions,
        List<RecurringExpenseDto> upcomingRecurring,
        List<SavingsGoalDto> savingsGoals,
        List<AnalyticsResponse.MonthlyTrendItem> monthlyTrend,
        List<AnalyticsResponse.CategoryBreakdownItem> categoryBreakdown,
        BigDecimal totalSavings,
        MonthlySavingsDto.MonthlyDeductionBreakdown monthlyBreakdown,
        List<MonthlySavingsDto.MonthlySavingsClosureDto> savingsHistory
) {
}
