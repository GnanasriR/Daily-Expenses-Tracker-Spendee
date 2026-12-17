package com.spendee.dto;

import java.math.BigDecimal;
import java.util.List;

public record BudgetSummaryResponse(
        String month,
        BudgetDto overallBudget,
        List<BudgetDto> categoryBudgets,
        List<BudgetDto> exceededBudgets,
        List<String> alerts,
        DailyLimitResponse dailyLimit,
        BigDecimal totalCategoryBudgeted,
        BigDecimal totalSpentThisMonth,
        String currencySymbol
) {
}
