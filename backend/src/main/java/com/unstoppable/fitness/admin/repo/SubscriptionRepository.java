package com.unstoppable.fitness.admin.repo;

import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubscriptionRepository extends JpaRepository<Subscription, UUID> {

    boolean existsByClientIdAndStatus(UUID clientId, SubscriptionStatus status);

    /** Latest period of a client, whatever its status. Used for "repeat last subscription". */
    Optional<Subscription> findFirstByClientIdOrderByEndDateDesc(UUID clientId);

    /**
     * Reminder job: fetches client, user and plan up front because the job runs outside a transaction.
     * Excludes subscriptions where the client already has a {@code SCHEDULED} renewal starting on or
     * after this subscription's end date, so pre-paid clients never receive expiry reminders.
     */
    @Query("""
            select s from Subscription s
              join fetch s.client c
              join fetch c.user
              join fetch s.plan
            where s.status = :status
              and s.endDate = :endDate
              and not exists (
                  select 1 from Subscription next
                  where next.client.id = c.id
                    and next.status = :scheduledStatus
                    and next.startDate >= s.endDate
              )""")
    List<Subscription> findForReminder(@Param("status") SubscriptionStatus status,
                                       @Param("endDate") LocalDate endDate,
                                       @Param("scheduledStatus") SubscriptionStatus scheduledStatus);

    /** Subscriptions whose end date is on or before the cutoff (used to list expirable ones). */
    @Query("""
            select s from Subscription s
              join fetch s.client c
              join fetch c.user
              join fetch s.plan
            where s.status = :status and s.endDate <= :cutoff
            order by s.endDate asc""")
    List<Subscription> findEndedOnOrBefore(@Param("status") SubscriptionStatus status,
                                           @Param("cutoff") LocalDate cutoff);

    /** Scheduled subscriptions ready to activate (startDate <= today), oldest first so chained renewals stay ordered. */
    @Query("""
            select s from Subscription s
              join fetch s.client
            where s.status = :status and s.startDate <= :date
            order by s.startDate asc, s.createdAt asc""")
    List<Subscription> findReadyToActivate(@Param("status") SubscriptionStatus status,
                                           @Param("date") LocalDate date);

    /** Active subscriptions for a client whose end date has been reached on or before the given date. */
    List<Subscription> findByClientIdAndStatusAndEndDateLessThanEqual(
            UUID clientId, SubscriptionStatus status, LocalDate date);

    /** Currently paused subscriptions, soonest to resume first. */
    @Query("""
            select s from Subscription s
              join fetch s.client c
              join fetch c.user
              join fetch s.plan
            where s.status = :status
            order by s.pauseUntil asc, s.endDate asc""")
    List<Subscription> findByStatusOrderByPauseUntil(@Param("status") SubscriptionStatus status);

    /** Paused subscriptions whose pause period has ended (pauseUntil <= today). */
    @Query("""
            select s from Subscription s
            where s.status = :status and s.pauseUntil <= :date
            order by s.pauseUntil asc""")
    List<Subscription> findReadyToResume(@Param("status") SubscriptionStatus status,
                                         @Param("date") LocalDate date);

    /** Scheduled subscriptions for a client starting on or after the given date. */
    @Query("""
            select s from Subscription s
            where s.client.id = :clientId
              and s.status = :status
              and s.startDate >= :fromDate
            order by s.startDate asc, s.createdAt asc""")
    List<Subscription> findScheduledFrom(@Param("clientId") UUID clientId,
                                         @Param("status") SubscriptionStatus status,
                                         @Param("fromDate") LocalDate fromDate);

    @Query("""
            select s from Subscription s
              join fetch s.client c
              join fetch c.user
              join fetch s.plan
            where c.id = :clientId
            order by s.startDate desc, s.createdAt desc""")
    List<Subscription> findHistory(@Param("clientId") UUID clientId);
}
