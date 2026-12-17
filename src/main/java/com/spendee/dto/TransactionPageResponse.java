package com.spendee.dto;

import java.math.BigDecimal;
import java.util.List;

public record TransactionPageResponse(
        List<TransactionDto> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        BigDecimal filteredIncomeTotal,
        BigDecimal filteredExpenseTotal,
        String currencySymbol
) {
}
