package com.spendee.dto;

import com.spendee.model.User;

public class ProfileForm {

    private String fullName;
    private String email;
    private String dob;
    private String phone;
    private String occupation;
    private String income;
    private String monthlyExpenses;
    private String savingsGoal;
    private String currency;
    private String financialGoal;

    public static ProfileForm fromUser(User user) {
        ProfileForm form = new ProfileForm();
        form.setFullName(user.getFullName());
        form.setEmail(user.getEmail());
        form.setDob(user.getDob());
        form.setPhone(user.getPhone());
        form.setOccupation(user.getOccupation());
        form.setIncome(user.getIncome());
        form.setMonthlyExpenses(user.getMonthlyExpenses());
        form.setSavingsGoal(user.getSavingsGoal());
        form.setCurrency(user.getCurrency());
        form.setFinancialGoal(user.getFinancialGoal());
        return form;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    // Snake-case binder alias for edit_details.html
    public void setFull_name(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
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

    // Aliases for userdetails.html ('expenses') and edit_details.html ('monthly_expenses')
    public void setExpenses(String expenses) {
        this.monthlyExpenses = expenses;
    }

    public void setMonthly_expenses(String monthlyExpenses) {
        this.monthlyExpenses = monthlyExpenses;
    }

    public String getSavingsGoal() {
        return savingsGoal;
    }

    public void setSavingsGoal(String savingsGoal) {
        this.savingsGoal = savingsGoal;
    }

    public void setSavings_goal(String savingsGoal) {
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

    public void setFinancial_goal(String financialGoal) {
        this.financialGoal = financialGoal;
    }
}
