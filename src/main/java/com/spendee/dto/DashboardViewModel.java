package com.spendee.dto;

import java.util.List;

public record DashboardViewModel(
        List<String> labels,
        List<Double> amounts,
        double monthSpent,
        double incomeVal,
        Double savingsPct,
        Double monthlySavingsAmount,
        String currencySymbol
) {
}
