package com.spendee.controller.api;

import com.spendee.dto.RecurringExpenseDto;
import com.spendee.dto.RecurringExpenseDto.RecurringSummaryResponse;
import com.spendee.dto.RecurringExpenseRequest;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.RecurringExpenseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/recurring")
public class RecurringExpenseApiController {

    private final RecurringExpenseService recurringExpenseService;
    private final CurrentUserService currentUserService;

    public RecurringExpenseApiController(
            RecurringExpenseService recurringExpenseService,
            CurrentUserService currentUserService) {
        this.recurringExpenseService = recurringExpenseService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public RecurringSummaryResponse summary() {
        return recurringExpenseService.getSummary(requireUser());
    }

    @PostMapping
    public ResponseEntity<RecurringExpenseDto> create(@Valid @RequestBody RecurringExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(recurringExpenseService.createRecurring(requireUser(), request));
    }

    @PutMapping("/{id}")
    public RecurringExpenseDto update(@PathVariable Long id, @Valid @RequestBody RecurringExpenseRequest request) {
        return recurringExpenseService.updateRecurring(requireUser(), id, request);
    }

    @PatchMapping("/{id}/toggle")
    public RecurringExpenseDto toggle(@PathVariable Long id) {
        return recurringExpenseService.toggleActive(requireUser(), id);
    }

    @PostMapping("/{id}/mark-cleared")
    public RecurringExpenseDto markCleared(@PathVariable Long id) {
        return recurringExpenseService.markCleared(requireUser(), id);
    }

    @PostMapping("/process-due")
    public Map<String, Object> processDue() {
        int notified = recurringExpenseService.processDueForUser(requireUser());
        return Map.of("generatedCount", 0, "notifiedCount", notified);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        recurringExpenseService.deleteRecurring(requireUser(), id);
        return ResponseEntity.noContent().build();
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
