package com.unstoppable.fitness.admin.model;

import com.unstoppable.fitness.admin.model.enums.ReminderType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.UUID;

/** One row per reminder actually delivered. The unique key guarantees each reminder is sent once. */
@Entity
@Table(name = "notification_log", uniqueConstraints = @UniqueConstraint(
        name = "uk_notification_once",
        columnNames = {"subscription_id", "recipient_id", "reminder_type", "channel"}))
@Getter
@Setter
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Enumerated(EnumType.STRING)
    @Column(name = "reminder_type", nullable = false, length = 30)
    private ReminderType type;

    @Column(nullable = false, length = 20)
    private String channel;

    @CreationTimestamp
    @Column(name = "sent_at", updatable = false)
    private Instant sentAt;

    public static NotificationLog of(Subscription s, User recipient, ReminderType type, String channel) {
        NotificationLog n = new NotificationLog();
        n.setSubscription(s);
        n.setRecipient(recipient);
        n.setType(type);
        n.setChannel(channel);
        return n;
    }
}
