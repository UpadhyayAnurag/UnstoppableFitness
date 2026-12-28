package com.unstoppable.fitness.admin.notification;

import com.unstoppable.fitness.admin.model.NotificationLog;
import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.ReminderMessage;
import com.unstoppable.fitness.admin.model.enums.ReminderType;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;

import com.unstoppable.fitness.admin.repo.NotificationLogRepository;
import com.unstoppable.fitness.admin.repo.SubscriptionRepository;
import com.unstoppable.fitness.admin.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Daily job. For each reminder type it finds ACTIVE subscriptions whose end date is
 * 2 days away, today, or 2 days ago, and messages the client and every ADMIN.
 *
 * Deliberately not @Transactional: a slow provider call must not hold a database connection.
 * The query fetches everything the job needs, so no lazy loading happens here.
 * If you run more than one app instance, guard run() with ShedLock.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReminderJob {

    private final SubscriptionRepository subscriptions;
    private final UserRepository users;
    private final NotificationLogRepository logs;
    private final List<MessageChannel> channels;   // Spring injects every MessageChannel bean
    private final Clock clock;

    @Scheduled(cron = "${app.reminders.cron:0 0 9 * * *}", zone = "${app.timezone:UTC}")
    public void scheduled() {
        runFor(LocalDate.now(clock));
    }

    /** Public so it can be called from a test or an admin trigger with any date. */
    public void runFor(LocalDate today) {
        List<User> management = users.findByRole(Role.ADMIN);

        for (ReminderType type : ReminderType.values()) {
            // today = endDate + daysFromExpiry  =>  endDate = today - daysFromExpiry
            LocalDate endDate = today.minusDays(type.daysFromExpiry());
            for (Subscription s : subscriptions.findForReminder(
                    SubscriptionStatus.ACTIVE, endDate, SubscriptionStatus.SCHEDULED)) {
                notifyRecipients(s, type, management);
            }
        }
    }

    private void notifyRecipients(Subscription s, ReminderType type, List<User> admins) {
        User clientUser = s.getClient().getUser();
        ReminderMessage message = new ReminderMessage(type,
                clientUser.getFirstName() + " " + clientUser.getLastName(),
                s.getPlan().getName(), s.getEndDate());

        Map<UUID, User> recipients = new LinkedHashMap<>();      // de-duplicates by user id
        admins.forEach(a -> recipients.put(a.getId(), a));
        recipients.put(clientUser.getId(), clientUser);

        for (User recipient : recipients.values()) {
            if (recipient.getPhone() == null || recipient.getPhone().isBlank()) {
                log.warn("No phone number for user {}, reminder {} skipped", recipient.getId(), type);
                continue;
            }
            for (MessageChannel channel : channels) {
                deliver(s, recipient, channel, message);
            }
        }
    }

    private void deliver(Subscription s, User recipient, MessageChannel channel, ReminderMessage message) {
        ReminderType type = message.type();
        if (logs.existsBySubscriptionIdAndRecipientIdAndTypeAndChannel(
                s.getId(), recipient.getId(), type, channel.name())) {
            return;                                              // already sent
        }
        try {
            channel.send(recipient.getPhone(), message);
            logs.save(NotificationLog.of(s, recipient, type, channel.name()));
        } catch (Exception e) {
            // No log row is written, so a re-run on the same day retries this one.
            log.warn("Reminder {} via {} failed for subscription {} / user {}",
                    type, channel.name(), s.getId(), recipient.getId(), e);
        }
    }
}
