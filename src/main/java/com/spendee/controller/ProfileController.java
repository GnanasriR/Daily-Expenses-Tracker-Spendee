package com.spendee.controller;

import com.spendee.dto.ActionFeedback;
import com.spendee.dto.ProfileForm;
import com.spendee.model.User;
import com.spendee.service.CurrentUserService;
import com.spendee.service.ProfileService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProfileController {

    private final ProfileService profileService;
    private final CurrentUserService currentUserService;

    public ProfileController(ProfileService profileService, CurrentUserService currentUserService) {
        this.profileService = profileService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/userdetails")
    public String userDetailsPage(Model model) {
        User user = requireAuthenticatedUser();
        model.addAttribute("user", user);
        model.addAttribute("profileForm", ProfileForm.fromUser(user));
        return "userdetails";
    }

    @PostMapping("/userdetails")
    public String saveUserDetails(
            @ModelAttribute ProfileForm profileForm,
            RedirectAttributes redirectAttributes) {
        User user = requireAuthenticatedUser();
        ActionFeedback feedback = profileService.updateProfile(user, profileForm, true);
        FlashHelper.apply(redirectAttributes, feedback);
        return feedback.success() ? "redirect:/index" : "redirect:/userdetails";
    }

    @GetMapping("/settings")
    public String settingsPage(Model model) {
        model.addAttribute("user", requireAuthenticatedUser());
        return "settings";
    }

    @GetMapping("/edit_details")
    public String editDetailsPage(Model model) {
        User user = requireAuthenticatedUser();
        model.addAttribute("user", user);
        model.addAttribute("profileForm", ProfileForm.fromUser(user));
        return "edit_details";
    }

    @PostMapping("/edit_details")
    public String updateEditDetails(
            @ModelAttribute ProfileForm profileForm,
            RedirectAttributes redirectAttributes) {
        User user = requireAuthenticatedUser();
        ActionFeedback feedback = profileService.updateProfile(user, profileForm, false);
        FlashHelper.apply(redirectAttributes, feedback);
        return feedback.success() ? "redirect:/settings" : "redirect:/edit_details";
    }

    private User requireAuthenticatedUser() {
        return currentUserService.getCurrentUser()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
