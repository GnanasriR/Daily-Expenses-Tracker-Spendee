package com.spendee.controller.api;

import com.spendee.dto.BudgetDto;
import com.spendee.dto.BudgetRequest;
import com.spendee.dto.BudgetSummaryResponse;
import com.spendee.dto.DailyLimitResponse;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.BudgetAndDailyLimitService;
import com.spendee.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/budgets")
public class BudgetApiController {

    private final BudgetAndDailyLimitService budgetAndDailyLimitService;
    private final CurrentUserService currentUserService;

    public BudgetApiController(
            BudgetAndDailyLimitService budgetAndDailyLimitService,
            CurrentUserService currentUserService) {
        this.budgetAndDailyLimitService = budgetAndDailyLimitService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public BudgetSummaryResponse summary(@RequestParam(required = false) String month) {
        return budgetAndDailyLimitService.getBudgetSummary(requireUser(), month);
    }

    @GetMapping("/daily-limit")
    public DailyLimitResponse dailyLimit() {
        return budgetAndDailyLimitService.calculateDailyLimit(requireUser());
    }

    @PostMapping
    public ResponseEntity<BudgetDto> saveOrUpdate(@Valid @RequestBody BudgetRequest request) {
        BudgetDto saved = budgetAndDailyLimitService.saveOrUpdateBudget(requireUser(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping
    public BudgetDto update(@Valid @RequestBody BudgetRequest request) {
        return budgetAndDailyLimitService.saveOrUpdateBudget(requireUser(), request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        budgetAndDailyLimitService.deleteBudget(requireUser(), id);
        return ResponseEntity.noContent().build();
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
