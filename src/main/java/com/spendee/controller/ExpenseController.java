package com.spendee.controller;

import com.spendee.dto.ActionFeedback;
import com.spendee.dto.IndexViewModel;
import com.spendee.model.PaymentMethod;
import com.spendee.model.TransactionType;
import com.spendee.model.User;
import com.spendee.service.BudgetAndDailyLimitService;
import com.spendee.service.CategoryService;
import com.spendee.service.CurrentUserService;
import com.spendee.service.ExpenseService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Optional;

@Controller
public class ExpenseController {

    private final ExpenseService expenseService;
    private final CurrentUserService currentUserService;
    private final CategoryService categoryService;
    private final BudgetAndDailyLimitService budgetAndDailyLimitService;

    public ExpenseController(
            ExpenseService expenseService,
            CurrentUserService currentUserService,
            CategoryService categoryService,
            BudgetAndDailyLimitService budgetAndDailyLimitService) {
        this.expenseService = expenseService;
        this.currentUserService = currentUserService;
        this.categoryService = categoryService;
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
    }

    @GetMapping("/index")
    public String index(
            @RequestParam(value = "login", required = false) String loginSuccess,
            @RequestParam(value = "logout", required = false) String logoutSuccess,
            Model model) {
        Optional<User> currentUserOpt = currentUserService.getCurrentUser();
        IndexViewModel viewModel = expenseService.getIndexView(currentUserOpt);

        if (currentUserOpt.isPresent() && loginSuccess != null && !model.containsAttribute("flashMessage")) {
            model.addAttribute("flashMessage", "Welcome back, " + currentUserOpt.get().getUsername() + "!");
            model.addAttribute("flashCategory", "success");
        } else if (currentUserOpt.isEmpty() && logoutSuccess != null && !model.containsAttribute("flashMessage")) {
            model.addAttribute("flashMessage", "You have been logged out.");
            model.addAttribute("flashCategory", "info");
        }

        if (currentUserOpt.isPresent()) {
            User user = currentUserOpt.get();
            model.addAttribute("categories", categoryService.getUserCategories(user, TransactionType.EXPENSE));
            model.addAttribute("dailyLimit", budgetAndDailyLimitService.calculateDailyLimit(user));
        }

        model.addAttribute("expenses", viewModel.expenses());
        model.addAttribute("totalAmount", viewModel.totalAmount());
        model.addAttribute("totalToday", viewModel.totalToday());
        model.addAttribute("today", viewModel.todayFormatted());
        model.addAttribute("savingsGoal", viewModel.savingsGoal());
        model.addAttribute("currencySymbol", viewModel.currencySymbol());
        return "index";
    }

    @PostMapping("/add_expense")
    public String addExpense(
            @RequestParam(value = "expense-name", required = false) String expenseName,
            @RequestParam(value = "expense-amount", required = false) String expenseAmount,
            @RequestParam(value = "category-id", required = false) Long categoryId,
            @RequestParam(value = "payment-method", required = false) PaymentMethod paymentMethod,
            RedirectAttributes redirectAttributes) {
        User user = currentUserService.getCurrentUser()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        ActionFeedback feedback = expenseService.addExpense(user, expenseName, expenseAmount, categoryId, paymentMethod);
        FlashHelper.apply(redirectAttributes, feedback);
        return "redirect:/index";
    }

    @PostMapping("/delete_expense/{expenseId}")
    public String deleteExpense(@PathVariable Integer expenseId, RedirectAttributes redirectAttributes) {
        User user = currentUserService.getCurrentUser()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        ActionFeedback feedback = expenseService.deleteExpense(user, expenseId);
        FlashHelper.apply(redirectAttributes, feedback);
        return "redirect:/index";
    }
}
