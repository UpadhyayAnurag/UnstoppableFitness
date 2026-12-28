package com.unstoppable.fitness.admin.repo;

import com.unstoppable.fitness.admin.model.NotificationLog;
import com.unstoppable.fitness.admin.model.enums.ReminderType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    boolean existsBySubscriptionIdAndRecipientIdAndTypeAndChannel(
            UUID subscriptionId, UUID recipientId, ReminderType type, String channel);
}
