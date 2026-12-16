package com.spendee.service;

import com.spendee.dto.DashboardViewModel;
import com.spendee.model.User;
import com.spendee.repository.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class DashboardService {

    private final ExpenseRepository expenseRepository;
    private final ValidationService validationService;

    public DashboardService(ExpenseRepository expenseRepository, ValidationService validationService) {
        this.expenseRepository = expenseRepository;
        this.validationService = validationService;
    }

    @Transactional(readOnly = true)
    public DashboardViewModel buildDashboard(User user) {
        String monthPrefix = LocalDate.now().toString().substring(0, 7);
        List<Object[]> grouped = expenseRepository.sumGroupedByNameForMonth(user.getId(), monthPrefix);

        List<String> labels = new ArrayList<>();
        List<Double> amounts = new ArrayList<>();
        for (Object[] row : grouped) {
            labels.add((String) row[0]);
            amounts.add(((Number) row[1]).doubleValue());
        }

        double monthSpent = expenseRepository.sumAmountByOwnerIdAndMonthPrefix(user.getId(), monthPrefix);
        double incomeVal = validationService.parseDoubleOrZero(user.getIncome());

        Double savingsPct = null;
        Double monthlySavingsAmount = null;
        if (incomeVal > 0) {
            monthlySavingsAmount = Math.max(0.0, incomeVal - monthSpent);
            double pct = (monthlySavingsAmount / incomeVal) * 100.0;
            savingsPct = Math.min(100.0, Math.round(pct * 100.0) / 100.0);
        }

        return new DashboardViewModel(
                labels,
                amounts,
                monthSpent,
                incomeVal,
                savingsPct,
                monthlySavingsAmount,
                validationService.extractCurrencySymbol(user.getCurrency())
        );
    }
}
