package com.spendee.service;

import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ValidationService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]+$");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$");
    private static final Pattern FULL_NAME_PATTERN = Pattern.compile("^[A-Za-z ]+$");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("^\\d+$");
    private static final Pattern CURRENCY_SYMBOL_PATTERN = Pattern.compile("\\(([^)]+)\\)");

    public boolean isValidUsername(String username) {
        return username != null && USERNAME_PATTERN.matcher(username).matches();
    }

    public boolean isValidPassword(String password) {
        return password != null && PASSWORD_PATTERN.matcher(password).matches();
    }

    public boolean isValidEmail(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        int atIndex = email.indexOf('@');
        if (atIndex <= 0 || atIndex == email.length() - 1) {
            return false;
        }
        String domain = email.substring(atIndex + 1);
        return domain.contains(".") && !domain.chars().anyMatch(Character::isDigit);
    }

    public boolean isValidFullName(String fullName) {
        return fullName == null || fullName.isEmpty() || FULL_NAME_PATTERN.matcher(fullName).matches();
    }

    public boolean isValidPhone(String phone) {
        return phone == null || phone.isEmpty() || (DIGITS_PATTERN.matcher(phone).matches() && phone.length() >= 10);
    }

    /**
     * Validates a YYYY-MM-DD date of birth and confirms the user is at least 12 years old.
     */
    public Optional<String> validateDob(String dobStr) {
        if (dobStr == null || dobStr.isEmpty()) {
            return Optional.empty();
        }
        try {
            LocalDate dob = LocalDate.parse(dobStr);
            int age = Period.between(dob, LocalDate.now()).getYears();
            if (age < 12) {
                return Optional.of("You must be at least 12 years old.");
            }
            return Optional.empty();
        } catch (Exception e) {
            return Optional.of("Invalid date of birth.");
        }
    }

    /**
     * Validates income, optional monthly expenses, and savings goal strings.
     */
    public Optional<String> validateFinancialInputs(String incomeStr, String expensesStr, String savingsGoalStr) {
        double inc = 0.0;
        double goal = 0.0;

        if (incomeStr != null && !incomeStr.isEmpty()) {
            try {
                inc = Double.parseDouble(incomeStr);
            } catch (NumberFormatException e) {
                return Optional.of("Income and Savings Goal must be numbers.");
            }
            if (inc < 0) {
                return Optional.of("Monthly income cannot be negative.");
            }
        }

        if (expensesStr != null && !expensesStr.isEmpty()) {
            try {
                double exp = Double.parseDouble(expensesStr);
                if (exp < 0) {
                    return Optional.of("Monthly expenses cannot be negative.");
                }
            } catch (NumberFormatException e) {
                return Optional.of("Monthly expenses must be a number.");
            }
        }

        if (savingsGoalStr != null && !savingsGoalStr.isEmpty()) {
            try {
                goal = Double.parseDouble(savingsGoalStr);
            } catch (NumberFormatException e) {
                return Optional.of("Income and Savings Goal must be numbers.");
            }
            if (goal < 0) {
                return Optional.of("Savings goal cannot be negative.");
            }
        }

        if (goal > inc) {
            return Optional.of("Savings goal cannot exceed monthly income.");
        }

        return Optional.empty();
    }

    public double parseDoubleOrZero(String value) {
        if (value == null || value.isBlank()) {
            return 0.0;
        }
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    public String extractCurrencySymbol(String currency) {
        if (currency == null || currency.isBlank() || "Other".equalsIgnoreCase(currency.trim())) {
            return "₹";
        }
        Matcher matcher = CURRENCY_SYMBOL_PATTERN.matcher(currency);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return currency.trim();
    }
}
