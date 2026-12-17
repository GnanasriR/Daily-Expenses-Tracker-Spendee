package com.spendee.dto;

import java.math.BigDecimal;

public record BudgetDto(
        Long id,
        Long categoryId,
        String categoryName,
        String categoryColor,
        boolean overall,
        String budgetMonth,
        BigDecimal budgetAmount,
        BigDecimal spentAmount,
        BigDecimal remainingAmount,
        BigDecimal utilizationPct,
        String alertLevel,
        boolean exceeded
) {
}
