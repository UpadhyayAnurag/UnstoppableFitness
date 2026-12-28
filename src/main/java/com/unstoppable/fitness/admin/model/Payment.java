package com.unstoppable.fitness.admin.model;

import com.unstoppable.fitness.admin.model.enums.PaymentMethod;
import com.unstoppable.fitness.admin.model.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/** One row per payment received. Keeps full history keyed by client_id (which equals user_id). */
@Entity
@Table(name = "payments", indexes = {
        @Index(name = "idx_payment_client", columnList = "client_id"),
        @Index(name = "idx_payment_subscription", columnList = "subscription_id"),
        @Index(name = "idx_payment_due_date", columnList = "due_date"),
        @Index(name = "idx_payment_paid_on", columnList = "paid_on")
})
@Getter
@Setter
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    /** Client primary key equals the user id (via @MapsId), so this column holds the user id. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "client_id", nullable = false)
    private ClientProfile client;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    /** Amount actually charged, frozen at payment time so later plan or discount edits never change history. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Column(name = "late_fee", precision = 10, scale = 2)
    private BigDecimal lateFee = BigDecimal.ZERO;

    /** Date this payment was supposed to be made by. */
    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "paid_on")
    private LocalDate paidOn;          // null = not paid yet

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status = PaymentStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PaymentMethod method;      // set when paid

    @Column(name = "transaction_ref", length = 100)
    private String transactionRef;     // CASH for Cash or UPI/Bank ref id

    /** Admin or ops user who recorded it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private User recordedBy;

    @Column(name = "updated_by", nullable = false)
    private String updatedBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @Transient
    public long getDaysLate() {
        LocalDate end = (paidOn != null) ? paidOn : LocalDate.now();
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, end));
    }

    public long daysLateOn(LocalDate referenceDate) {
        LocalDate end = (paidOn != null) ? paidOn : referenceDate;
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, end));
    }
}
