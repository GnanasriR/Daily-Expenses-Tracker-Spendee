package com.spendee.service;

import com.spendee.dto.ActionFeedback;
import com.spendee.dto.SignupForm;
import com.spendee.model.User;
import com.spendee.repository.UserRepository;
import com.spendee.security.CustomUserDetails;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ValidationService validationService;
    private final SecurityContextRepository securityContextRepository;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            ValidationService validationService,
            SecurityContextRepository securityContextRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.validationService = validationService;
        this.securityContextRepository = securityContextRepository;
    }

    @Transactional
    public ActionFeedback registerAndSignIn(
            SignupForm form,
            HttpServletRequest request,
            HttpServletResponse response) {
        String usernameVal = form.getUsername() == null ? "" : form.getUsername().trim();
        String emailVal = form.getEmail() == null ? "" : form.getEmail().trim();
        String passwordVal = form.getPassword() == null ? "" : form.getPassword();

        if (!validationService.isValidUsername(usernameVal)) {
            return ActionFeedback.error("danger", "Username can contain only letters, numbers, and underscores.");
        }
        if (!validationService.isValidPassword(passwordVal)) {
            return ActionFeedback.error("danger", "Password must be at least 8 characters, include a digit and a special character.");
        }
        if (!validationService.isValidEmail(emailVal)) {
            return ActionFeedback.error("danger", "Email must include @ and . and contain no digits in the domain.");
        }
        if (userRepository.existsByUsernameOrEmail(usernameVal, emailVal)) {
            return ActionFeedback.error("warning", "Username or email already exists. Please choose another.");
        }

        String hashedPassword = passwordEncoder.encode(passwordVal);
        User newUser = userRepository.save(new User(usernameVal, emailVal, hashedPassword));

        CustomUserDetails userDetails = new CustomUserDetails(newUser);
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authToken);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);

        return ActionFeedback.ok("success", "Your account has been created! Please fill in your details to get started.");
    }
}
