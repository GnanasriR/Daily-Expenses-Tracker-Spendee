package com.spendee.dto;

import com.spendee.model.Expense;
import java.util.List;

public record IndexViewModel(
        List<Expense> expenses,
        double totalAmount,
        double totalToday,
        String todayFormatted,
        String savingsGoal,
        String currencySymbol
) {
}
