package com.unstoppable.fitness.admin.model;

import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One row per paid period of membership. Renewing creates a new row, so history is kept. */
@Entity
@Table(name = "subscriptions", indexes = {
        @Index(name = "idx_subscription_end_date", columnList = "end_date"),
        @Index(name = "idx_subscription_client", columnList = "client_id")
})
@Getter
@Setter
public class Subscription {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private ClientProfile client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private Plan plan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status = SubscriptionStatus.ACTIVE;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** Expiry date: the day the membership runs out. Reminders and overdue days count from here. */
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @Column(name = "cancelled_on")
    private LocalDate cancelledOn;

    @Column(name = "paused_on")
    private LocalDate pausedOn;

    /** Date on which a PAUSED subscription automatically returns to ACTIVE. */
    @Column(name = "pause_until")
    private LocalDate pauseUntil;

    @Column(name = "last_reminded_on")
    private LocalDate lastRemindedOn;

    /** Stops two staff members renewing or expiring the same row at the same moment. */
    @Version
    private Long version;

    @OneToMany(mappedBy = "subscription", cascade = CascadeType.ALL)
    private List<Payment> payments = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    public void addPayment(Payment payment) {
        payments.add(payment);
        payment.setSubscription(this);
    }
}
