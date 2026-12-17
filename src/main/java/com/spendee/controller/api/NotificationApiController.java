package com.spendee.controller.api;

import com.spendee.dto.NotificationDto;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationApiController {

    private final NotificationService notificationService;
    private final CurrentUserService currentUserService;

    public NotificationApiController(NotificationService notificationService, CurrentUserService currentUserService) {
        this.notificationService = notificationService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public Map<String, Object> list() {
        User user = requireUser();
        List<NotificationDto> items = notificationService.getNotifications(user);
        long unreadCount = notificationService.getUnreadCount(user);
        return Map.of("notifications", items, "unreadCount", unreadCount);
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@PathVariable Long id) {
        notificationService.markAsRead(requireUser(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> markAllRead() {
        notificationService.markAllAsRead(requireUser());
        return ResponseEntity.noContent().build();
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
