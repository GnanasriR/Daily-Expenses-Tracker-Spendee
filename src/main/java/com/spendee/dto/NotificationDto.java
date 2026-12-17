package com.spendee.dto;

import com.spendee.model.NotificationSeverity;
import com.spendee.model.NotificationType;

import java.time.LocalDateTime;

public record NotificationDto(
        Long id,
        String title,
        String message,
        NotificationType type,
        NotificationSeverity severity,
        boolean read,
        LocalDateTime createdAt
) {
}
