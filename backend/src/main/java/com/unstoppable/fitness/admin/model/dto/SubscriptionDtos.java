package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.PaymentDtos.PaymentDetails;
import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;
import com.unstoppable.fitness.admin.service.SubscriptionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public final class SubscriptionDtos {

    private SubscriptionDtos() {
    }

    /** Start a client on a plan and record their first payment. {@code startDate} defaults to today when omitted. */
    public record ActivateRequest(
            @NotNull UUID clientId,
            @NotNull UUID planId,
            LocalDate startDate,
            @NotNull @Valid PaymentDetails payment) {
    }

    /** Record that the client paid. planId empty means "repeat the last plan". */
    public record RenewRequest(
            @NotNull UUID clientId,
            UUID planId,
            @NotNull @Valid PaymentDetails payment) {
    }

    /** Pause an active subscription and push its end date forward by {@code days} (capped at 900). */
    public record PauseRequest(
            @NotNull @Min(1) @Max(SubscriptionService.MAX_PAUSE_DAYS) Integer days) {
    }

    public record SubscriptionResponse(
            UUID id, UUID clientId, String clientName, UUID planId, String planName,
            LocalDate startDate, LocalDate endDate, SubscriptionStatus status, long overdueDays,
            LocalDate pausedOn, LocalDate pauseUntil) {

        public static SubscriptionResponse from(Subscription s, LocalDate today) {
            User u = s.getClient().getUser();
            long overdue = s.getStatus() == SubscriptionStatus.ACTIVE
                    ? Math.max(0, ChronoUnit.DAYS.between(s.getEndDate(), today))
                    : 0;
            return new SubscriptionResponse(
                    s.getId(),
                    s.getClient().getId(),
                    u.getFirstName() + " " + u.getLastName(),
                    s.getPlan().getId(),
                    s.getPlan().getName(),
                    s.getStartDate(),
                    s.getEndDate(),
                    s.getStatus(),
                    overdue,
                    s.getPausedOn(),
                    s.getPauseUntil());
        }
    }
}
