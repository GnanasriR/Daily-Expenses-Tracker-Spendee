package com.spendee.controller.api;

import com.spendee.exception.UnauthorizedAccessException;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.ValidationService;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    private final CurrentUserService currentUserService;
    private final ValidationService validationService;

    public AuthApiController(CurrentUserService currentUserService, ValidationService validationService) {
        this.currentUserService = currentUserService;
        this.validationService = validationService;
    }

    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken csrfToken) {
        Map<String, String> res = new LinkedHashMap<>();
        res.put("token", csrfToken.getToken());
        res.put("headerName", csrfToken.getHeaderName());
        res.put("parameterName", csrfToken.getParameterName());
        return res;
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        User user = currentUserService.getCurrentUser()
                .orElseThrow(() -> new UnauthorizedAccessException("Authentication required."));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("username", user.getUsername());
        res.put("email", user.getEmail());
        res.put("fullName", user.getFullName());
        res.put("dob", user.getDob());
        res.put("phone", user.getPhone());
        res.put("occupation", user.getOccupation());
        res.put("income", user.getIncome());
        res.put("monthlyExpenses", user.getMonthlyExpenses());
        res.put("savingsGoal", user.getSavingsGoal());
        res.put("currency", user.getCurrency());
        res.put("financialGoal", user.getFinancialGoal());
        res.put("totalSavings", user.getTotalSavings());
        res.put("currencySymbol", validationService.extractCurrencySymbol(user.getCurrency()));
        return res;
    }
}
