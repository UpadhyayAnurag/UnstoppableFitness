package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.model.ClientProfile;
import com.unstoppable.fitness.admin.model.Payment;
import com.unstoppable.fitness.admin.model.Plan;
import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.PaymentDtos.PaymentDetails;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.ActivateRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.SubscriptionResponse;
import com.unstoppable.fitness.admin.model.enums.PaymentMethod;
import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;
import com.unstoppable.fitness.admin.repo.ClientProfileRepository;
import com.unstoppable.fitness.admin.repo.PaymentRepository;
import com.unstoppable.fitness.admin.repo.PlanRepository;
import com.unstoppable.fitness.admin.repo.SubscriptionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionActivateTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 31);

    @Mock
    private SubscriptionRepository subscriptions;
    @Mock
    private PaymentRepository payments;
    @Mock
    private ClientProfileRepository clients;
    @Mock
    private PlanRepository plans;

    private SubscriptionService service;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-31T10:00:00Z"), ZoneOffset.UTC);
        service = new SubscriptionService(subscriptions, payments, clients, plans, fixedClock);
    }

    private ClientProfile client(UUID clientId) {
        User user = User.builder()
                .id(clientId)
                .firstName("Neha")
                .lastName("Kapoor")
                .email("neha@test.com")
                .build();
        ClientProfile cp = new ClientProfile();
        cp.setId(clientId);
        cp.setUser(user);
        return cp;
    }

    private Plan plan(UUID planId, int months, String price) {
        Plan p = new Plan();
        p.setId(planId);
        p.setName("Monthly Pro");
        p.setDurationMonths(months);
        p.setPrice(new BigDecimal(price));
        p.setActive(true);
        return p;
    }

    @Test
    void activateWithPastStartDateBackdatesPeriodAndPayment() {
        UUID clientId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();
        LocalDate pastStart = LocalDate.of(2026, 11, 20);

        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.ACTIVE)).thenReturn(false);
        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.PAUSED)).thenReturn(false);
        when(clients.findById(clientId)).thenReturn(Optional.of(client(clientId)));
        when(plans.findById(planId)).thenReturn(Optional.of(plan(planId, 1, "1500.00")));

        User actor = User.builder().email("admin@test.com").build();
        ActivateRequest req = new ActivateRequest(
                clientId, planId, pastStart, new PaymentDetails(PaymentMethod.CASH, "CASH-01"));

        SubscriptionResponse res = service.activate(req, actor);

        assertThat(res.status()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(res.startDate()).isEqualTo(pastStart);
        assertThat(res.endDate()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(res.overdueDays()).isEqualTo(11);

        ArgumentCaptor<Payment> paymentCaptor = ArgumentCaptor.forClass(Payment.class);
        verify(payments).save(paymentCaptor.capture());
        Payment savedPayment = paymentCaptor.getValue();
        assertThat(savedPayment.getDueDate()).isEqualTo(pastStart);
        assertThat(savedPayment.getPaidOn()).isEqualTo(pastStart);
        assertThat(savedPayment.getDaysLate()).isZero();
    }

    @Test
    void activateWithoutStartDateDefaultsToToday() {
        UUID clientId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();

        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.ACTIVE)).thenReturn(false);
        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.PAUSED)).thenReturn(false);
        when(clients.findById(clientId)).thenReturn(Optional.of(client(clientId)));
        when(plans.findById(planId)).thenReturn(Optional.of(plan(planId, 3, "4000.00")));

        User actor = User.builder().email("admin@test.com").build();
        ActivateRequest req = new ActivateRequest(
                clientId, planId, null, new PaymentDetails(PaymentMethod.UPI, "UPI-99"));

        SubscriptionResponse res = service.activate(req, actor);

        assertThat(res.startDate()).isEqualTo(TODAY);
        assertThat(res.endDate()).isEqualTo(TODAY.plusMonths(3));
        assertThat(res.overdueDays()).isZero();
    }

    @Test
    void activateRejectsFutureStartDate() {
        UUID clientId = UUID.randomUUID();
        UUID planId = UUID.randomUUID();

        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.ACTIVE)).thenReturn(false);
        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.PAUSED)).thenReturn(false);
        when(clients.findById(clientId)).thenReturn(Optional.of(client(clientId)));
        when(plans.findById(planId)).thenReturn(Optional.of(plan(planId, 1, "1500.00")));

        User actor = User.builder().email("admin@test.com").build();
        ActivateRequest req = new ActivateRequest(
                clientId, planId, TODAY.plusDays(1), new PaymentDetails(PaymentMethod.UPI, "UPI-100"));

        assertThatThrownBy(() -> service.activate(req, actor))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("future");
    }
}
