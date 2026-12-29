package com.spendee.model;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "\"user\"")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false, unique = true, length = 80)
    private String username;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(nullable = false, length = 60)
    private String password;

    @Column(name = "full_name", length = 120)
    private String fullName;

    @Column(length = 20)
    private String dob;

    @Column(length = 20)
    private String phone;

    @Column(length = 80)
    private String occupation;

    @Column(length = 50)
    private String income;

    @Column(name = "monthly_expenses", length = 50)
    private String monthlyExpenses;

    @Column(name = "savings_goal", length = 50)
    private String savingsGoal;

    @Column(length = 10)
    private String currency;

    @Column(name = "financial_goal", length = 80)
    private String financialGoal;

    @Column(name = "total_savings", precision = 15, scale = 2)
    private java.math.BigDecimal totalSavings = java.math.BigDecimal.ZERO;

    @OneToMany(mappedBy = "owner", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Expense> expenses = new ArrayList<>();

    public User() {
    }

    public User(String username, String email, String password) {
        this.username = username;
        this.email = email;
        this.password = password;
    }

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getDob() {
        return dob;
    }

    public void setDob(String dob) {
        this.dob = dob;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getOccupation() {
        return occupation;
    }

    public void setOccupation(String occupation) {
        this.occupation = occupation;
    }

    public String getIncome() {
        return income;
    }

    public void setIncome(String income) {
        this.income = income;
    }

    public String getMonthlyExpenses() {
        return monthlyExpenses;
    }

    public void setMonthlyExpenses(String monthlyExpenses) {
        this.monthlyExpenses = monthlyExpenses;
    }

    public String getSavingsGoal() {
        return savingsGoal;
    }

    public void setSavingsGoal(String savingsGoal) {
        this.savingsGoal = savingsGoal;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public String getFinancialGoal() {
        return financialGoal;
    }

    public void setFinancialGoal(String financialGoal) {
        this.financialGoal = financialGoal;
    }

    public java.math.BigDecimal getTotalSavings() {
        return totalSavings != null ? totalSavings : java.math.BigDecimal.ZERO;
    }

    public void setTotalSavings(java.math.BigDecimal totalSavings) {
        this.totalSavings = totalSavings != null ? totalSavings : java.math.BigDecimal.ZERO;
    }

    public List<Expense> getExpenses() {
        return expenses;
    }

    public void setExpenses(List<Expense> expenses) {
        this.expenses = expenses;
    }
}
