package com.spendee.controller;

import com.spendee.dto.ActionFeedback;
import com.spendee.dto.SignupForm;
import com.spendee.service.AuthService;
import com.spendee.service.CurrentUserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final AuthService authService;
    private final CurrentUserService currentUserService;

    public AuthController(AuthService authService, CurrentUserService currentUserService) {
        this.authService = authService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/")
    public String home() {
        return "redirect:/index";
    }

    @GetMapping("/login")
    public String loginPage(@RequestParam(value = "error", required = false) String error, Model model) {
        if (currentUserService.isAuthenticated()) {
            return "redirect:/index";
        }
        if (error != null) {
            model.addAttribute("flashMessage", "Login Failed. Please check your username/email and password.");
            model.addAttribute("flashCategory", "danger");
        }
        return "login";
    }

    @GetMapping("/signup")
    public String signupPage(Model model) {
        if (currentUserService.isAuthenticated()) {
            return "redirect:/index";
        }
        model.addAttribute("signupForm", new SignupForm());
        return "signup";
    }

    @PostMapping("/signup")
    public String signup(
            @ModelAttribute SignupForm signupForm,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes) {
        if (currentUserService.isAuthenticated()) {
            return "redirect:/index";
        }

        ActionFeedback feedback = authService.registerAndSignIn(signupForm, request, response);
        FlashHelper.apply(redirectAttributes, feedback);
        return feedback.success() ? "redirect:/userdetails" : "redirect:/signup";
    }
}
