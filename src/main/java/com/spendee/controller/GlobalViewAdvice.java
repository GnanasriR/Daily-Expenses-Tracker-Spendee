package com.spendee.controller;

import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Optional;

@ControllerAdvice(basePackages = "com.spendee.controller")
public class GlobalViewAdvice {

    private final CurrentUserService currentUserService;
    private final NotificationService notificationService;

    public GlobalViewAdvice(CurrentUserService currentUserService, NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.notificationService = notificationService;
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }

    @ModelAttribute("unreadNotificationsCount")
    public long unreadNotificationsCount() {
        Optional<User> userOpt = currentUserService.getCurrentUser();
        return userOpt.map(notificationService::getUnreadCount).orElse(0L);
    }
}
