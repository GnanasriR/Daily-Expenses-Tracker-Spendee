package com.spendee.controller.api;

import com.spendee.dto.AnalyticsResponse;
import com.spendee.dto.DashboardViewModel;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.AnalyticsService;
import com.spendee.service.CurrentUserService;
import com.spendee.service.DashboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AnalyticsApiController {

    private final AnalyticsService analyticsService;
    private final DashboardService dashboardService;
    private final CurrentUserService currentUserService;

    public AnalyticsApiController(
            AnalyticsService analyticsService,
            DashboardService dashboardService,
            CurrentUserService currentUserService) {
        this.analyticsService = analyticsService;
        this.dashboardService = dashboardService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/analytics")
    public AnalyticsResponse analytics(@RequestParam(required = false) String month) {
        return analyticsService.getAnalytics(requireUser(), month);
    }

    @GetMapping("/dashboard")
    public DashboardViewModel dashboard() {
        return dashboardService.buildDashboard(requireUser());
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
