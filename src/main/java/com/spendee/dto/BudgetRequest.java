package com.spendee.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;

public class BudgetRequest {

    private Long categoryId;

    @Pattern(regexp = "^\\d{4}-\\d{2}$", message = "Budget month must be in YYYY-MM format.")
    private String budgetMonth;

    @NotNull(message = "Budget amount is required.")
    @DecimalMin(value = "0.01", message = "Budget amount must be greater than zero.")
    @Digits(integer = 13, fraction = 2, message = "Budget amount can have at most 2 decimal places.")
    private BigDecimal amount;

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public String getBudgetMonth() {
        return budgetMonth;
    }

    public void setBudgetMonth(String budgetMonth) {
        this.budgetMonth = budgetMonth;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }
}
