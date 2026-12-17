package com.spendee.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ExpenseGroupSummaryDto(
        Long id,
        String name,
        String description,
        int memberCount,
        int expenseCount,
        BigDecimal totalSpent,
        BigDecimal pendingBalanceTotal,
        LocalDateTime createdAt
) {
}
