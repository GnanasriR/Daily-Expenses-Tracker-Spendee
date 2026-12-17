package com.spendee.dto;

import com.spendee.model.TransactionType;

public record CategoryDto(
        Long id,
        String name,
        TransactionType type,
        String color,
        boolean isDefault
) {
}
