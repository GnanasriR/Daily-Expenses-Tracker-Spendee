package com.spendee.service;

import com.spendee.dto.ActionFeedback;
import com.spendee.dto.ProfileForm;
import com.spendee.model.User;
import com.spendee.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class ProfileService {

    private final UserRepository userRepository;
    private final ValidationService validationService;

    public ProfileService(UserRepository userRepository, ValidationService validationService) {
        this.userRepository = userRepository;
        this.validationService = validationService;
    }

    @Transactional
    public ActionFeedback updateProfile(User user, ProfileForm form, boolean allowEmailUpdate) {
        String fullName = trimToEmpty(form.getFullName());
        String emailVal = trimToEmpty(form.getEmail());
        if (emailVal.isEmpty()) {
            emailVal = user.getEmail();
        }
        String dobStr = trimToEmpty(form.getDob());
        String phone = trimToEmpty(form.getPhone());
        String occupation = trimToEmpty(form.getOccupation());
        String income = trimToEmpty(form.getIncome());
        String expenses = trimToEmpty(form.getMonthlyExpenses());
        String savingsGoal = trimToEmpty(form.getSavingsGoal());
        String currency = trimToEmpty(form.getCurrency());
        String financialGoal = trimToEmpty(form.getFinancialGoal());

        if (!validationService.isValidFullName(fullName)) {
            return ActionFeedback.error("danger", "Full name should contain letters and spaces only.");
        }
        if (!validationService.isValidEmail(emailVal)) {
            return ActionFeedback.error("danger", "Email must include @ and . and contain no digits in the domain.");
        }
        if (allowEmailUpdate && !emailVal.equals(user.getEmail()) && userRepository.existsByEmailAndIdNot(emailVal, user.getId())) {
            return ActionFeedback.error("danger", "That email address is already registered to another account.");
        }
        if (!validationService.isValidPhone(phone)) {
            return ActionFeedback.error("danger", "Phone number must be at least 10 digits and digits only.");
        }

        Optional<String> dobError = validationService.validateDob(dobStr);
        if (dobError.isPresent()) {
            return ActionFeedback.error("danger", dobError.get());
        }

        Optional<String> financialError = validationService.validateFinancialInputs(income, expenses, savingsGoal);
        if (financialError.isPresent()) {
            return ActionFeedback.error("danger", financialError.get());
        }

        if (allowEmailUpdate) {
            user.setEmail(emailVal);
        }
        user.setFullName(emptyToNull(fullName));
        user.setDob(emptyToNull(dobStr));
        user.setPhone(emptyToNull(phone));
        user.setOccupation(emptyToNull(occupation));
        user.setIncome(emptyToNull(income));
        user.setMonthlyExpenses(emptyToNull(expenses));
        user.setSavingsGoal(emptyToNull(savingsGoal));
        user.setCurrency(emptyToNull(currency));
        user.setFinancialGoal(emptyToNull(financialGoal));

        userRepository.save(user);
        String successMsg = allowEmailUpdate
                ? "Your details have been saved successfully!"
                : "Profile updated successfully.";
        return ActionFeedback.ok("success", successMsg);
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String emptyToNull(String value) {
        return value.isEmpty() ? null : value;
    }
}
