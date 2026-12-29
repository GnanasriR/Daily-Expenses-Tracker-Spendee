package com.spendee.controller.api;

import com.spendee.dto.MonthlySavingsDto.MonthlySavingsClosureDto;
import com.spendee.dto.MonthlySavingsDto.SavingsSummaryResponse;
import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.MonthlySavingsService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/savings")
public class MonthlySavingsApiController {

    private final MonthlySavingsService monthlySavingsService;
    private final CurrentUserService currentUserService;

    public MonthlySavingsApiController(
            MonthlySavingsService monthlySavingsService,
            CurrentUserService currentUserService) {
        this.monthlySavingsService = monthlySavingsService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public SavingsSummaryResponse summary() {
        return monthlySavingsService.getSummary(requireUser());
    }

    @PostMapping("/close-month")
    public MonthlySavingsClosureDto closeMonth(@RequestParam(required = false) String month) {
        return monthlySavingsService.closeMonthManually(requireUser(), month);
    }

    private User requireUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));
    }
}
