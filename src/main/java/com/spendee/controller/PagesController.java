package com.spendee.controller;

import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.ValidationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;

@Controller
public class PagesController {

    private final CurrentUserService currentUserService;
    private final ValidationService validationService;

    public PagesController(CurrentUserService currentUserService, ValidationService validationService) {
        this.currentUserService = currentUserService;
        this.validationService = validationService;
    }

    @GetMapping("/transactions")
    public String transactionsPage(Model model) {
        return preparePage(model, "transactions");
    }

    @GetMapping("/budgets")
    public String budgetsPage(Model model) {
        return preparePage(model, "budgets");
    }

    @GetMapping("/analytics")
    public String analyticsPage(Model model) {
        return preparePage(model, "analytics");
    }

    @GetMapping("/goals")
    public String goalsPage(Model model) {
        return preparePage(model, "goals");
    }

    @GetMapping("/recurring")
    public String recurringPage(Model model) {
        return preparePage(model, "recurring");
    }

    @GetMapping("/groups")
    public String groupsPage(Model model) {
        return preparePage(model, "groups");
    }

    @GetMapping("/reports")
    public String reportsPage(Model model) {
        return preparePage(model, "reports");
    }

    private String preparePage(Model model, String viewName) {
        User user = currentUserService.getCurrentUser()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        model.addAttribute("user", user);
        model.addAttribute("currencySymbol", validationService.extractCurrencySymbol(user.getCurrency()));
        model.addAttribute("currentMonth", YearMonth.now().toString());
        return viewName;
    }
}
