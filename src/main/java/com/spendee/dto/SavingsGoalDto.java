package com.spendee.dto;

import com.spendee.model.GoalStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SavingsGoalDto(
        Long id,
        String title,
        BigDecimal targetAmount,
        BigDecimal savedAmount,
        BigDecimal remainingAmount,
        BigDecimal completionPct,
        LocalDate targetDate,
        GoalStatus status,
        List<ContributionDto> contributions
) {
    public record ContributionDto(
            Long id,
            BigDecimal amount,
            String note,
            LocalDate contributionDate
    ) {}
}
