package com.spendee.controller.api;

import com.spendee.dto.ContributionRequest;
import com.spendee.dto.SavingsGoalDto;
import com.spendee.dto.SavingsGoalRequest;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.SavingsGoalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/goals")
public class SavingsGoalApiController {

    private final SavingsGoalService savingsGoalService;
    private final CurrentUserService currentUserService;

    public SavingsGoalApiController(SavingsGoalService savingsGoalService, CurrentUserService currentUserService) {
        this.savingsGoalService = savingsGoalService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<SavingsGoalDto> list() {
        return savingsGoalService.getGoals(requireUser());
    }

    @PostMapping
    public ResponseEntity<SavingsGoalDto> create(@Valid @RequestBody SavingsGoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(savingsGoalService.createGoal(requireUser(), request));
    }

    @PutMapping("/{id}")
    public SavingsGoalDto update(@PathVariable Long id, @Valid @RequestBody SavingsGoalRequest request) {
        return savingsGoalService.updateGoal(requireUser(), id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        savingsGoalService.deleteGoal(requireUser(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/contributions")
    public ResponseEntity<SavingsGoalDto> addContribution(
            @PathVariable Long id,
            @Valid @RequestBody ContributionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(savingsGoalService.addContribution(requireUser(), id, request));
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
