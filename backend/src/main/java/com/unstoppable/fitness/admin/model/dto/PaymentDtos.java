package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.Payment;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.enums.PaymentMethod;
import com.unstoppable.fitness.admin.model.enums.PaymentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class PaymentDtos {

    private PaymentDtos() {
    }

    /** How the money was received. The amount comes from the plan, not from the caller. */
    public record PaymentDetails(
            @NotNull PaymentMethod method,
            @Size(max = 100) String reference) {
    }

    public record PaymentResponse(
            UUID id, UUID clientId, String clientName, UUID subscriptionId,
            BigDecimal amount, BigDecimal lateFee, LocalDate dueDate, LocalDate paidOn,
            long daysLate, PaymentStatus status, PaymentMethod method,
            String transactionRef, String updatedBy) {

        public static PaymentResponse from(Payment p) {
            User u = p.getClient().getUser();
            return new PaymentResponse(
                    p.getId(),
                    p.getClient().getId(),
                    u.getFirstName() + " " + u.getLastName(),
                    p.getSubscription().getId(),
                    p.getAmount(),
                    p.getLateFee(),
                    p.getDueDate(),
                    p.getPaidOn(),
                    p.getDaysLate(),
                    p.getStatus(),
                    p.getMethod(),
                    p.getTransactionRef(),
                    p.getUpdatedBy());
        }
    }
}
