package com.spendee.dto;

public record ActionFeedback(boolean success, String category, String message) {

    public static ActionFeedback ok(String category, String message) {
        return new ActionFeedback(true, category, message);
    }

    public static ActionFeedback error(String category, String message) {
        return new ActionFeedback(false, category, message);
    }
}
