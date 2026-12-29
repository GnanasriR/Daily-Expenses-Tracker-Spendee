package com.spendee.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class MonthlySavingsDto {

    private MonthlySavingsDto() {
    }

    public record MonthlyDeductionBreakdown(
            String month,
            BigDecimal income,
            BigDecimal regularExpenses,
            BigDecimal recurringExpenses,
            BigDecimal savingsContributions,
            BigDecimal splitExpenses,
            BigDecimal totalDeductions,
            BigDecimal remainingIncome,
            BigDecimal rolloverEligible
    ) {}

    public record MonthlySavingsClosureDto(
            Long id,
            String closureMonth,
            BigDecimal incomeAmount,
            BigDecimal regularExpensesAmount,
            BigDecimal recurringExpensesAmount,
            BigDecimal savingsContributionsAmount,
            BigDecimal splitExpensesAmount,
            BigDecimal totalDeductionsAmount,
            BigDecimal rolledOverAmount,
            LocalDateTime closedAt
    ) {}

    public record SavingsSummaryResponse(
            BigDecimal totalSavings,
            MonthlyDeductionBreakdown currentMonth,
            List<MonthlySavingsClosureDto> history,
            String currencySymbol
    ) {}
}
