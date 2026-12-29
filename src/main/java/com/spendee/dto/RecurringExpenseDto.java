package com.spendee.dto;

import com.spendee.model.PaymentMethod;
import com.spendee.model.RecurringFrequency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record RecurringExpenseDto(
        Long id,
        String description,
        BigDecimal amount,
        Long categoryId,
        String categoryName,
        PaymentMethod paymentMethod,
        String paymentMethodLabel,
        RecurringFrequency frequency,
        LocalDate startDate,
        LocalDate nextPaymentDate,
        LocalDate lastGeneratedDate,
        boolean active,
        boolean overdue,
        boolean dueToday,
        boolean clearedThisMonth,
        LocalDate nextClearAvailableDate
) {
    public record RecurringSummaryResponse(
            List<RecurringExpenseDto> all,
            List<RecurringExpenseDto> upcoming,
            List<RecurringExpenseDto> overdue,
            BigDecimal monthlyEstimatedTotal,
            String currencySymbol
    ) {}
}
