package com.spendee.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AnalyticsResponse(
        String month,
        BigDecimal todaySpent,
        BigDecimal weekSpent,
        BigDecimal monthSpent,
        BigDecimal monthIncome,
        BigDecimal monthSavings,
        BigDecimal savingsPct,
        BigDecimal avgDailySpending,
        String highestSpendingCategory,
        BigDecimal highestSpendingCategoryAmount,
        LocalDate highestSpendingDay,
        BigDecimal highestSpendingDayAmount,
        BigDecimal previousMonthSpent,
        BigDecimal monthChangeAmount,
        BigDecimal monthChangePct,
        List<CategoryBreakdownItem> categoryBreakdown,
        List<MonthlyTrendItem> monthlyTrend,
        List<DailyTrendItem> dailyTrend,
        List<PaymentMethodBreakdownItem> paymentMethodBreakdown,
        String currencySymbol
) {
    public record CategoryBreakdownItem(
            String categoryName,
            String color,
            BigDecimal amount,
            long count,
            BigDecimal percentage
    ) {}

    public record MonthlyTrendItem(
            String month,
            String label,
            BigDecimal income,
            BigDecimal expense
    ) {}

    public record DailyTrendItem(
            LocalDate date,
            String label,
            BigDecimal amount
    ) {}

    public record PaymentMethodBreakdownItem(
            String paymentMethod,
            String label,
            BigDecimal amount,
            long count
    ) {}
}
