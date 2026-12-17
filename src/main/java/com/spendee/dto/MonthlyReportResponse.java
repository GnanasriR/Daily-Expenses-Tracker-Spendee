package com.spendee.dto;

import java.math.BigDecimal;
import java.util.List;

public record MonthlyReportResponse(
        String month,
        String monthLabel,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        BigDecimal netSavings,
        BigDecimal savingsPct,
        BigDecimal previousMonthExpense,
        BigDecimal expenseChangeAmount,
        BigDecimal expenseChangePct,
        List<AnalyticsResponse.CategoryBreakdownItem> categoryBreakdown,
        List<AnalyticsResponse.PaymentMethodBreakdownItem> paymentMethodBreakdown,
        List<TransactionDto> transactions,
        String currencySymbol
) {
}
