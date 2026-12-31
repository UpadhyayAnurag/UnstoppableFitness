package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.ClientProfile;
import com.unstoppable.fitness.admin.model.Plan;
import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.PaymentDtos.PaymentDetails;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.ActivateRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.PauseRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.SubscriptionResponse;
import com.unstoppable.fitness.admin.model.enums.PaymentMethod;
import com.unstoppable.fitness.admin.model.enums.SubscriptionStatus;
import com.unstoppable.fitness.admin.repo.ClientProfileRepository;
import com.unstoppable.fitness.admin.repo.PaymentRepository;
import com.unstoppable.fitness.admin.repo.PlanRepository;
import com.unstoppable.fitness.admin.repo.SubscriptionRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SubscriptionPauseTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 29);

    @Mock
    private SubscriptionRepository subscriptions;
    @Mock
    private PaymentRepository payments;
    @Mock
    private ClientProfileRepository clients;
    @Mock
    private PlanRepository plans;

    private SubscriptionService service;
    private Validator validator;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-29T06:00:00Z"), ZoneOffset.UTC);
        service = new SubscriptionService(subscriptions, payments, clients, plans, fixedClock);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private Subscription activeSubscription(UUID subId, UUID clientId, LocalDate start, LocalDate end) {
        User user = User.builder()
                .id(clientId)
                .firstName("Aarav")
                .lastName("Sharma")
                .build();

        ClientProfile client = new ClientProfile();
        client.setId(clientId);
        client.setUser(user);

        Plan plan = new Plan();
        plan.setId(UUID.randomUUID());
        plan.setName("Monthly Pro");

        Subscription s = new Subscription();
        s.setId(subId);
        s.setClient(client);
        s.setPlan(plan);
        s.setStatus(SubscriptionStatus.ACTIVE);
        s.setStartDate(start);
        s.setEndDate(end);
        return s;
    }

    @Test
    void pausePushesEndDateSetsPausedStatusAndShiftsScheduledRenewals() {
        UUID subId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        Subscription active = activeSubscription(subId, clientId, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1));
        Subscription scheduled = activeSubscription(UUID.randomUUID(), clientId, LocalDate.of(2027, 1, 1), LocalDate.of(2027, 2, 1));
        scheduled.setStatus(SubscriptionStatus.SCHEDULED);

        when(subscriptions.findById(subId)).thenReturn(Optional.of(active));
        when(subscriptions.findScheduledFrom(clientId, SubscriptionStatus.SCHEDULED, LocalDate.of(2027, 1, 1)))
                .thenReturn(List.of(scheduled));

        SubscriptionResponse res = service.pause(subId, 15);

        assertThat(res.status()).isEqualTo(SubscriptionStatus.PAUSED);
        assertThat(res.endDate()).isEqualTo(LocalDate.of(2027, 1, 16));
        assertThat(res.pausedOn()).isEqualTo(TODAY);
        assertThat(res.pauseUntil()).isEqualTo(TODAY.plusDays(15));
        assertThat(res.overdueDays()).isZero();

        assertThat(scheduled.getStartDate()).isEqualTo(LocalDate.of(2027, 1, 16));
        assertThat(scheduled.getEndDate()).isEqualTo(LocalDate.of(2027, 2, 16));
    }

    @Test
    void pauseAllowsMax900DaysAndRejectsAbove900OrNonPositive() {
        UUID subId = UUID.randomUUID();
        UUID clientId = UUID.randomUUID();
        Subscription active = activeSubscription(subId, clientId, LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 1));
        when(subscriptions.findById(subId)).thenReturn(Optional.of(active));
        when(subscriptions.findScheduledFrom(clientId, SubscriptionStatus.SCHEDULED, LocalDate.of(2027, 1, 1)))
                .thenReturn(List.of());

        SubscriptionResponse res = service.pause(subId, 900);
        assertThat(res.endDate()).isEqualTo(LocalDate.of(2027, 1, 1).plusDays(900));
        assertThat(res.pauseUntil()).isEqualTo(TODAY.plusDays(900));

        assertThatThrownBy(() -> service.pause(subId, 901))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("900");
        assertThatThrownBy(() -> service.pause(subId, 0))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.pause(subId, -10))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.pause(subId, null))
                .isInstanceOf(BusinessException.class);

        assertThat(validator.validate(new PauseRequest(1))).isEmpty();
        assertThat(validator.validate(new PauseRequest(900))).isEmpty();
        assertThat(validator.validate(new PauseRequest(0))).isNotEmpty();
        assertThat(validator.validate(new PauseRequest(901))).isNotEmpty();
        assertThat(validator.validate(new PauseRequest(null))).isNotEmpty();
    }

    @Test
    void pauseRejectsNonActiveAndMissingSubscriptions() {
        UUID missingId = UUID.randomUUID();
        when(subscriptions.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.pause(missingId, 10))
                .isInstanceOf(NotFoundException.class);

        UUID pausedId = UUID.randomUUID();
        Subscription paused = activeSubscription(pausedId, UUID.randomUUID(), TODAY.minusDays(10), TODAY.plusDays(20));
        paused.setStatus(SubscriptionStatus.PAUSED);
        when(subscriptions.findById(pausedId)).thenReturn(Optional.of(paused));

        assertThatThrownBy(() -> service.pause(pausedId, 10))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Only ACTIVE subscriptions can be paused");
    }

    @Test
    void activateBlocksClientWithPausedSubscription() {
        UUID clientId = UUID.randomUUID();
        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.ACTIVE)).thenReturn(false);
        when(subscriptions.existsByClientIdAndStatus(clientId, SubscriptionStatus.PAUSED)).thenReturn(true);

        ActivateRequest req = new ActivateRequest(clientId, UUID.randomUUID(), null, new PaymentDetails(PaymentMethod.UPI, "ref"));
        assertThatThrownBy(() -> service.activate(req, User.builder().build()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("paused");
    }

    @Test
    void resumePausedSubscriptionsReturnsDueRowsToActive() {
        Subscription paused = activeSubscription(UUID.randomUUID(), UUID.randomUUID(), TODAY.minusDays(30), TODAY.plusDays(15));
        paused.setStatus(SubscriptionStatus.PAUSED);
        paused.setPausedOn(TODAY.minusDays(10));
        paused.setPauseUntil(TODAY);

        when(subscriptions.findReadyToResume(SubscriptionStatus.PAUSED, TODAY)).thenReturn(List.of(paused));

        int resumed = service.resumePausedSubscriptions(TODAY);

        assertThat(resumed).isEqualTo(1);
        assertThat(paused.getStatus()).isEqualTo(SubscriptionStatus.ACTIVE);
        assertThat(paused.getPausedOn()).isNull();
        assertThat(paused.getPauseUntil()).isNull();
        assertThat(paused.getEndDate()).isEqualTo(TODAY.plusDays(15));
    }
}
