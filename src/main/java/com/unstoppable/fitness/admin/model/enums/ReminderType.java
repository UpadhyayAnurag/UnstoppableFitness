package com.unstoppable.fitness.admin.model.enums;

/** daysFromExpiry: negative = before the end date, 0 = on it, positive = after it. */
public enum ReminderType {
    BEFORE_2_DAYS(-2, "gym_expiry_before_2_days"),
    ON_EXPIRY_DAY(0, "gym_expiry_today"),
    AFTER_2_DAYS(2, "gym_expiry_after_2_days");

    private final int daysFromExpiry;
    private final String templateName;

    ReminderType(int daysFromExpiry, String templateName) {
        this.daysFromExpiry = daysFromExpiry;
        this.templateName = templateName;
    }

    public int daysFromExpiry() {
        return daysFromExpiry;
    }

    /** Name of the pre-approved WhatsApp message template for this reminder. */
    public String templateName() {
        return templateName;
    }
}
