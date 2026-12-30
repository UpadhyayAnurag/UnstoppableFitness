package com.unstoppable.fitness.admin.model.enums;

public enum SubscriptionStatus {
    /** Current period. Overdue is derived: ACTIVE and endDate in the past. */
    ACTIVE,
    /** Temporarily paused for a requested period; auto-resumes to ACTIVE on pauseUntil. */
    PAUSED,
    /** Paid in advance for a future period; promoted to ACTIVE by the scheduled job on startDate. */
    SCHEDULED,
    /** A later period has taken over after this period reached its end date, so reminders stop. */
    RENEWED,
    CANCELLED,
    /** Closed by admin/ops after overdue threshold. */
    EXPIRED
}
