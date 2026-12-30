package com.unstoppable.fitness.admin.notification;

import com.unstoppable.fitness.admin.service.SubscriptionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Daily job that promotes {@code SCHEDULED} subscriptions to {@code ACTIVE} once their
 * start date (= previous active plan's end date) is reached, and marks the finished
 * {@code ACTIVE} subscriptions as {@code RENEWED}.
 *
 * Scheduled at midnight (00:00) in {@code app.timezone} so transitions finish before
 * {@link ReminderJob} runs at 09:00.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionTransitionJob {

    private final SubscriptionService subscriptionService;
    private final Clock clock;

    @Scheduled(cron = "${app.subscriptions.transition-cron:0 0 0 * * *}", zone = "${app.timezone:UTC}")
    public void scheduled() {
        runFor(LocalDate.now(clock));
    }

    /** Public so it can be triggered for a specific date in tests or admin tools. */
    public int runFor(LocalDate today) {
        int resumed = subscriptionService.resumePausedSubscriptions(today);
        if (resumed > 0) {
            log.info("Resumed {} paused subscription(s) to ACTIVE for {}", resumed, today);
        }
        int transitioned = subscriptionService.transitionScheduledSubscriptions(today);
        if (transitioned > 0) {
            log.info("Transitioned {} scheduled subscription(s) to ACTIVE for {}", transitioned, today);
        }
        return resumed + transitioned;
    }
}
