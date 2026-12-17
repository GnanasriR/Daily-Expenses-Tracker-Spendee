package com.spendee.controller;

import com.spendee.dto.DashboardViewModel;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.DashboardService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

@Controller
public class DashboardController {

    private final DashboardService dashboardService;
    private final CurrentUserService currentUserService;

    public DashboardController(DashboardService dashboardService, CurrentUserService currentUserService) {
        this.dashboardService = dashboardService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model) {
        User user = currentUserService.getCurrentUser()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        DashboardViewModel vm = dashboardService.buildDashboard(user);
        model.addAttribute("user", user);
        model.addAttribute("vm", vm);
        model.addAttribute("labels", vm.labels());
        model.addAttribute("amounts", vm.amounts());
        model.addAttribute("monthSpent", vm.monthSpent());
        model.addAttribute("incomeVal", vm.incomeVal());
        model.addAttribute("savingsPct", vm.savingsPct());
        model.addAttribute("monthlySavingsAmount", vm.monthlySavingsAmount());
        model.addAttribute("currencySymbol", vm.currencySymbol());
        return "dashboard";
    }
}
