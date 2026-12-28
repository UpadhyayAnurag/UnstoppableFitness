package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.PaymentDtos.PaymentDetails;
import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public final class SubscriptionDtos {

    private SubscriptionDtos() {
    }

    /** Start a client on a plan and record their first payment. */
    public record ActivateRequest(
            @NotNull UUID clientId,
            @NotNull UUID planId,
            @NotNull @Valid PaymentDetails payment) {
    }

    /** Record that the client paid. planId empty means "repeat the last plan". */
    public record RenewRequest(
            @NotNull UUID clientId,
            UUID planId,
            @NotNull @Valid PaymentDetails payment) {
    }

    public record SubscriptionResponse(
            UUID id, UUID clientId, String clientName, UUID planId, String planName,
            LocalDate startDate, LocalDate endDate, SubscriptionStatus status, long overdueDays) {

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
                    overdue);
        }
    }
}
