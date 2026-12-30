package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.enums.ReminderType;

import java.time.LocalDate;

/** Channel-neutral content. Each channel decides how to render it. */
public record ReminderMessage(ReminderType type, String clientName, String planName, LocalDate expiryDate) {

    /** Human-readable text rendering for free-form text delivery (e.g. testing or logs). */
    public String toPlainText() {
        return switch (type) {
            case BEFORE_2_DAYS -> String.format(
                    "Hi %s, reminder: your %s membership expires on %s (in 2 days).",
                    clientName, planName, expiryDate);
            case ON_EXPIRY_DAY -> String.format(
                    "Hi %s, reminder: your %s membership expires today (%s).",
                    clientName, planName, expiryDate);
            case AFTER_2_DAYS -> String.format(
                    "Hi %s, your %s membership expired on %s (2 days ago). Please renew to continue access.",
                    clientName, planName, expiryDate);
        };
    }
}
