package com.spendee.dto;

import java.math.BigDecimal;

public record DailyLimitResponse(
        boolean hasMonthlyBudget,
        String month,
        BigDecimal monthlyBudget,
        BigDecimal monthSpent,
        BigDecimal remainingBudget,
        int remainingDays,
        BigDecimal recommendedDailyLimit,
        BigDecimal todaySpent,
        boolean limitExceeded,
        boolean negativeBudget,
        String statusMessage,
        String currencySymbol
) {
}
