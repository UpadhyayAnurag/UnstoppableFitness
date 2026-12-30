package com.unstoppable.fitness.admin.notification;

import com.unstoppable.fitness.admin.model.dto.ReminderMessage;

/**
 * One delivery medium. To add SMS or email later, implement this and register it as a Spring bean.
 * ReminderJob picks up every implementation automatically.
 */
public interface MessageChannel {

    /** Stored in notification_log, so keep it stable. */
    String name();

    /** Throw on failure. The job logs it and retries on the next run that day. */
    void send(String phone, ReminderMessage message);

    /** Direct free-form text message (used for testing delivery or ad-hoc notifications). */
    void sendText(String phone, String text);
}
