package com.spendee.dto;

import com.spendee.model.PaymentMethod;
import com.spendee.model.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TransactionDto(
        Long id,
        TransactionType type,
        String description,
        BigDecimal amount,
        Long categoryId,
        String categoryName,
        String categoryColor,
        PaymentMethod paymentMethod,
        String paymentMethodLabel,
        LocalDate transactionDate,
        boolean recurring
) {
}
