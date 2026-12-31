package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.ClientProfile;
import com.unstoppable.fitness.admin.model.Payment;
import com.unstoppable.fitness.admin.model.Plan;
import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.PaymentDtos.PaymentDetails;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.ActivateRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.RenewRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.SubscriptionResponse;
import com.unstoppable.fitness.admin.model.enums.PaymentStatus;
import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;

import com.unstoppable.fitness.admin.repo.ClientProfileRepository;
import com.unstoppable.fitness.admin.repo.PaymentRepository;
import com.unstoppable.fitness.admin.repo.PlanRepository;
import com.unstoppable.fitness.admin.repo.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SubscriptionService {

    /** A subscription may be expired once it is overdue by at least this many days. */
    public static final int EXPIRE_AFTER_OVERDUE_DAYS = 2;

    /** Maximum number of days a membership may be paused/postponed in one pause request. */
    public static final int MAX_PAUSE_DAYS = 900;

    private final SubscriptionRepository subscriptions;
    private final PaymentRepository payments;
    private final ClientProfileRepository clients;
    private final PlanRepository plans;
    private final Clock clock;

    // ---------------------------------------------------------------- 1. activate

    @Transactional
    public SubscriptionResponse activate(ActivateRequest req, User actor) {
        if (subscriptions.existsByClientIdAndStatus(req.clientId(), SubscriptionStatus.ACTIVE)
                || subscriptions.existsByClientIdAndStatus(req.clientId(), SubscriptionStatus.PAUSED)) {
            throw new BusinessException("Client already has an active or paused subscription. Use renew instead.");
        }
        ClientProfile client = clients.findById(req.clientId())
                .orElseThrow(() -> new NotFoundException("Client " + req.clientId()));
        Plan plan = activePlan(req.planId());

        LocalDate today = today();
        LocalDate start = (req.startDate() != null) ? req.startDate() : today;
        if (start.isAfter(today)) {
            throw new BusinessException("Subscription start date cannot be in the future.");
        }
        Subscription s = startPeriod(client, plan, start, start, start, SubscriptionStatus.ACTIVE, req.payment(), actor);
        return SubscriptionResponse.from(s, today);
    }

    // ---------------------------------------------------------------- 2. record payment / renew (repeat or new plan)

    /**
     * Records that a client paid. planId == null repeats the last plan.
     * <ul>
     *   <li>Last period ACTIVE or SCHEDULED and ending in the future ({@code endDate > today}):
     *       keeps the existing period untouched and creates the new period as {@code SCHEDULED}
     *       starting on {@code last.endDate}. The scheduled transition job promotes it to
     *       {@code ACTIVE} (and marks the old period {@code RENEWED}) once that day arrives.</li>
     *   <li>Last period ACTIVE and ending today or overdue ({@code endDate <= today}):
     *       marks the old period {@code RENEWED} and activates the new period immediately starting
     *       at {@code last.endDate} so the billing cycle does not drift.</li>
     *   <li>Last period EXPIRED or CANCELLED: the client is starting fresh, so the new period
     *       starts today as {@code ACTIVE} and the payment is not counted as late.</li>
     * </ul>
     */
    @Transactional
    public SubscriptionResponse renew(RenewRequest req, User actor) {
        Subscription last = subscriptions.findFirstByClientIdOrderByEndDateDesc(req.clientId())
                .orElseThrow(() -> new BusinessException(
                        "Client has no previous subscription. Use activate instead."));

        UUID planId = (req.planId() != null) ? req.planId() : last.getPlan().getId();
        Plan plan = activePlan(planId);

        LocalDate today = today();
        boolean lapsed = last.getStatus() == SubscriptionStatus.EXPIRED
                || last.getStatus() == SubscriptionStatus.CANCELLED;
        boolean futureRenewal = !lapsed && last.getEndDate().isAfter(today);

        LocalDate start = lapsed ? today : last.getEndDate();
        LocalDate dueDate = lapsed ? today : last.getEndDate();
        SubscriptionStatus newStatus = futureRenewal ? SubscriptionStatus.SCHEDULED : SubscriptionStatus.ACTIVE;

        if (!lapsed && !futureRenewal) {
            last.setStatus(SubscriptionStatus.RENEWED);
        }

        Subscription s = startPeriod(last.getClient(), plan, start, dueDate, today, newStatus, req.payment(), actor);
        return SubscriptionResponse.from(s, today);
    }

    // ---------------------------------------------------------------- pause / resume

    /**
     * Pauses an {@code ACTIVE} subscription for {@code days} days (1..{@value #MAX_PAUSE_DAYS}):
     * sets status to {@code PAUSED}, records {@code pausedOn}/{@code pauseUntil}, and pushes
     * {@code endDate} forward by {@code days}. Any {@code SCHEDULED} renewals starting on or
     * after the old end date are shifted forward by the same number of days so periods do not overlap.
     */
    @Transactional
    public SubscriptionResponse pause(UUID subscriptionId, Integer days) {
        if (days == null || days < 1 || days > MAX_PAUSE_DAYS) {
            throw new BusinessException("Pause duration must be between 1 and " + MAX_PAUSE_DAYS + " days.");
        }
        Subscription s = subscriptions.findById(subscriptionId)
                .orElseThrow(() -> new NotFoundException("Subscription " + subscriptionId));
        if (s.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new BusinessException(
                    "Only ACTIVE subscriptions can be paused (current status: " + s.getStatus() + ")");
        }

        LocalDate today = today();
        LocalDate oldEndDate = s.getEndDate();
        s.setEndDate(oldEndDate.plusDays(days));
        s.setStatus(SubscriptionStatus.PAUSED);
        s.setPausedOn(today);
        s.setPauseUntil(today.plusDays(days));

        List<Subscription> scheduledRenewals = subscriptions.findScheduledFrom(
                s.getClient().getId(), SubscriptionStatus.SCHEDULED, oldEndDate);
        for (Subscription scheduled : scheduledRenewals) {
            scheduled.setStartDate(scheduled.getStartDate().plusDays(days));
            scheduled.setEndDate(scheduled.getEndDate().plusDays(days));
        }

        return SubscriptionResponse.from(s, today);
    }

    /**
     * Resumes all {@code PAUSED} subscriptions whose {@code pauseUntil <= today} back to {@code ACTIVE}.
     */
    @Transactional
    public int resumePausedSubscriptions(LocalDate today) {
        List<Subscription> dueResume = subscriptions.findReadyToResume(SubscriptionStatus.PAUSED, today);
        for (Subscription s : dueResume) {
            s.setStatus(SubscriptionStatus.ACTIVE);
            s.setPausedOn(null);
            s.setPauseUntil(null);
        }
        return dueResume.size();
    }

    /** Subscriptions currently in the {@code PAUSED} state, soonest to resume first. */
    @Transactional(readOnly = true)
    public List<SubscriptionResponse> findPaused() {
        LocalDate today = today();
        return subscriptions.findByStatusOrderByPauseUntil(SubscriptionStatus.PAUSED)
                .stream().map(s -> SubscriptionResponse.from(s, today)).toList();
    }

    /**
     * Promotes all {@code SCHEDULED} subscriptions whose {@code startDate <= today} to {@code ACTIVE}
     * and marks any {@code ACTIVE} subscription for the same client whose {@code endDate <= today}
     * as {@code RENEWED}. Processes oldest {@code startDate} first so chained renewals stay consistent
     * even if a scheduled run was missed.
     */
    @Transactional
    public int transitionScheduledSubscriptions(LocalDate today) {
        List<Subscription> dueScheduled = subscriptions.findReadyToActivate(SubscriptionStatus.SCHEDULED, today);
        int transitioned = 0;

        for (Subscription scheduled : dueScheduled) {
            UUID clientId = scheduled.getClient().getId();
            List<Subscription> endingActive = subscriptions
                    .findByClientIdAndStatusAndEndDateLessThanEqual(clientId, SubscriptionStatus.ACTIVE, today);
            for (Subscription active : endingActive) {
                active.setStatus(SubscriptionStatus.RENEWED);
            }
            scheduled.setStatus(SubscriptionStatus.ACTIVE);
            transitioned++;
        }
        return transitioned;
    }

    // ---------------------------------------------------------------- 3. expire (post 10 days overdue)

    @Transactional
    public SubscriptionResponse expire(UUID subscriptionId) {
        Subscription s = subscriptions.findById(subscriptionId)
                .orElseThrow(() -> new NotFoundException("Subscription " + subscriptionId));
        if (s.getStatus() != SubscriptionStatus.ACTIVE) {
            throw new BusinessException(
                    "Only ACTIVE subscriptions can be expired (current status: " + s.getStatus() + ")");
        }
        LocalDate today = today();
        long overdue = ChronoUnit.DAYS.between(s.getEndDate(), today);
        if (overdue < EXPIRE_AFTER_OVERDUE_DAYS) {
            throw new BusinessException("Subscription can be expired only when overdue by "
                    + EXPIRE_AFTER_OVERDUE_DAYS + "+ days (currently " + Math.max(0, overdue) + ")");
        }
        s.setStatus(SubscriptionStatus.EXPIRED);
        return SubscriptionResponse.from(s, today);
    }

    /** Subscriptions that have reached the overdue threshold and can be expired now. */
    @Transactional(readOnly = true)
    public List<SubscriptionResponse> findExpirable() {
        LocalDate today = today();
        return subscriptions
                .findEndedOnOrBefore(SubscriptionStatus.ACTIVE, today.minusDays(EXPIRE_AFTER_OVERDUE_DAYS))
                .stream().map(s -> SubscriptionResponse.from(s, today)).toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionResponse> historyForClient(UUID clientId) {
        LocalDate today = today();
        return subscriptions.findHistory(clientId).stream()
                .map(s -> SubscriptionResponse.from(s, today)).toList();
    }

    // ---------------------------------------------------------------- internals

    /** Creates a new paid period plus its payment row in the caller's transaction. */
    private Subscription startPeriod(ClientProfile client, Plan plan, LocalDate start, LocalDate dueDate,
                                     LocalDate paidOn, SubscriptionStatus status, PaymentDetails pay, User actor) {
        Subscription s = new Subscription();
        s.setClient(client);
        s.setPlan(plan);
        s.setStartDate(start);
        s.setEndDate(start.plusMonths(plan.getDurationMonths()));
        s.setStatus(status);
        subscriptions.save(s);

        Payment p = new Payment();
        p.setClient(client);                       // client_id = user_id via @MapsId
        p.setSubscription(s);
        p.setAmount(plan.priceOn(start));          // discount applied here, then frozen on the row
        p.setDueDate(dueDate);
        p.setPaidOn(paidOn);
        p.setStatus(PaymentStatus.PAID);
        p.setMethod(pay.method());
        p.setTransactionRef(pay.reference());
        p.setRecordedBy(actor);
        p.setUpdatedBy(actor.getEmail());
        s.addPayment(p);
        payments.save(p);
        return s;
    }

    private Plan activePlan(UUID planId) {
        Plan plan = plans.findById(planId).orElseThrow(() -> new NotFoundException("Plan " + planId));
        if (!plan.isActive()) {
            throw new BusinessException("Plan '" + plan.getName() + "' is retired. Choose another plan.");
        }
        return plan;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }
}
