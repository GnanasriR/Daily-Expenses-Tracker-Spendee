package com.spendee.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "monthly_savings_closures",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_closure_user_month", columnNames = {"user_id", "closure_month"})
    },
    indexes = {
        @Index(name = "idx_closure_user_month", columnList = "user_id, closure_month")
    }
)
public class MonthlySavingsClosure {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "closure_month", nullable = false, length = 7)
    private String closureMonth;

    @Column(name = "income_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal incomeAmount = BigDecimal.ZERO;

    @Column(name = "regular_expenses_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal regularExpensesAmount = BigDecimal.ZERO;

    @Column(name = "recurring_expenses_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal recurringExpensesAmount = BigDecimal.ZERO;

    @Column(name = "savings_contributions_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal savingsContributionsAmount = BigDecimal.ZERO;

    @Column(name = "split_expenses_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal splitExpensesAmount = BigDecimal.ZERO;

    @Column(name = "total_deductions_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalDeductionsAmount = BigDecimal.ZERO;

    @Column(name = "rolled_over_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal rolledOverAmount = BigDecimal.ZERO;

    @Column(name = "closed_at", nullable = false, updatable = false)
    private LocalDateTime closedAt;

    public MonthlySavingsClosure() {
    }

    @PrePersist
    protected void onCreate() {
        this.closedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public String getClosureMonth() {
        return closureMonth;
    }

    public void setClosureMonth(String closureMonth) {
        this.closureMonth = closureMonth;
    }

    public BigDecimal getIncomeAmount() {
        return incomeAmount;
    }

    public void setIncomeAmount(BigDecimal incomeAmount) {
        this.incomeAmount = incomeAmount;
    }

    public BigDecimal getRegularExpensesAmount() {
        return regularExpensesAmount;
    }

    public void setRegularExpensesAmount(BigDecimal regularExpensesAmount) {
        this.regularExpensesAmount = regularExpensesAmount;
    }

    public BigDecimal getRecurringExpensesAmount() {
        return recurringExpensesAmount;
    }

    public void setRecurringExpensesAmount(BigDecimal recurringExpensesAmount) {
        this.recurringExpensesAmount = recurringExpensesAmount;
    }

    public BigDecimal getSavingsContributionsAmount() {
        return savingsContributionsAmount;
    }

    public void setSavingsContributionsAmount(BigDecimal savingsContributionsAmount) {
        this.savingsContributionsAmount = savingsContributionsAmount;
    }

    public BigDecimal getSplitExpensesAmount() {
        return splitExpensesAmount;
    }

    public void setSplitExpensesAmount(BigDecimal splitExpensesAmount) {
        this.splitExpensesAmount = splitExpensesAmount;
    }

    public BigDecimal getTotalDeductionsAmount() {
        return totalDeductionsAmount;
    }

    public void setTotalDeductionsAmount(BigDecimal totalDeductionsAmount) {
        this.totalDeductionsAmount = totalDeductionsAmount;
    }

    public BigDecimal getRolledOverAmount() {
        return rolledOverAmount;
    }

    public void setRolledOverAmount(BigDecimal rolledOverAmount) {
        this.rolledOverAmount = rolledOverAmount;
    }

    public LocalDateTime getClosedAt() {
        return closedAt;
    }
}
