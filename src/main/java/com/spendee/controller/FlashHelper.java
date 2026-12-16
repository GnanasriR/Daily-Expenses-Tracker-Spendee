package com.spendee.controller;

import com.spendee.dto.ActionFeedback;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

final class FlashHelper {

    private FlashHelper() {
    }

    static void apply(RedirectAttributes redirectAttributes, ActionFeedback feedback) {
        redirectAttributes.addFlashAttribute("flashMessage", feedback.message());
        redirectAttributes.addFlashAttribute("flashCategory", feedback.category());
    }
}
