package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.PasswordResetRequest;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ChangePasswordRequest;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ForgotPasswordRequest;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ForgotPasswordResponse;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.PasswordResetRequestResponse;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ResetPasswordRequest;
import com.unstoppable.fitness.admin.model.dto.UserSummary;
import com.unstoppable.fitness.admin.model.enums.PasswordResetStatus;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.repo.PasswordResetRequestRepository;
import com.unstoppable.fitness.admin.repo.UserRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordResetRequestRepository resetRequests;
    @Mock
    private PasswordEncoder passwordEncoder;

    private PasswordService service;
    private Validator validator;

    @BeforeEach
    void setUp() {
        service = new PasswordService(userRepository, resetRequests, passwordEncoder);
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    private User buildUser(Role role, boolean enabled, boolean mustChange) {
        return User.builder()
                .id(UUID.randomUUID())
                .email(role.name().toLowerCase() + "@test.com")
                .firstName("Test")
                .lastName(role.name())
                .phone("9999999999")
                .role(role)
                .password("encoded-old")
                .isEnabled(enabled)
                .isAccountNonExpired(true)
                .mustChangePassword(mustChange)
                .build();
    }

    @Test
    void requestResetCreatesPendingRequestForEnabledUserAndReturnsGenericMessage() {
        User ops = buildUser(Role.OPS, true, false);
        when(userRepository.findByEmail(ops.getEmail())).thenReturn(Optional.of(ops));
        when(resetRequests.existsByUserIdAndStatus(ops.getId(), PasswordResetStatus.PENDING)).thenReturn(false);

        ForgotPasswordResponse res = service.requestReset(new ForgotPasswordRequest(ops.getEmail(), "  Forgot password  "));

        assertThat(res.message()).isEqualTo(PasswordService.GENERIC_FORGOT_MESSAGE);
        ArgumentCaptor<PasswordResetRequest> captor = ArgumentCaptor.forClass(PasswordResetRequest.class);
        verify(resetRequests).save(captor.capture());
        assertThat(captor.getValue().getUser()).isSameAs(ops);
        assertThat(captor.getValue().getStatus()).isEqualTo(PasswordResetStatus.PENDING);
        assertThat(captor.getValue().getReason()).isEqualTo("Forgot password");
    }

    @Test
    void requestResetAvoidsEnumerationAndSkipsMissingDisabledOrDuplicate() {
        when(userRepository.findByEmail("missing@test.com")).thenReturn(Optional.empty());
        assertThat(service.requestReset(new ForgotPasswordRequest("missing@test.com", null)).message())
                .isEqualTo(PasswordService.GENERIC_FORGOT_MESSAGE);

        User disabled = buildUser(Role.CLIENT, false, false);
        when(userRepository.findByEmail(disabled.getEmail())).thenReturn(Optional.of(disabled));
        assertThat(service.requestReset(new ForgotPasswordRequest(disabled.getEmail(), null)).message())
                .isEqualTo(PasswordService.GENERIC_FORGOT_MESSAGE);

        User duplicate = buildUser(Role.OPS, true, false);
        when(userRepository.findByEmail(duplicate.getEmail())).thenReturn(Optional.of(duplicate));
        when(resetRequests.existsByUserIdAndStatus(duplicate.getId(), PasswordResetStatus.PENDING)).thenReturn(true);
        assertThat(service.requestReset(new ForgotPasswordRequest(duplicate.getEmail(), null)).message())
                .isEqualTo(PasswordService.GENERIC_FORGOT_MESSAGE);

        verify(resetRequests, never()).save(any());
    }

    @Test
    void changeOwnPasswordValidatesCurrentUpdatesHashAndClearsFlag() {
        User ops = buildUser(Role.OPS, true, true);
        when(passwordEncoder.matches("WrongPass1", "encoded-old")).thenReturn(false);
        assertThatThrownBy(() -> service.changeOwnPassword(ops, new ChangePasswordRequest("WrongPass1", "NewPass123")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("incorrect");

        when(passwordEncoder.matches("TempPass1", "encoded-old")).thenReturn(true);
        assertThatThrownBy(() -> service.changeOwnPassword(ops, new ChangePasswordRequest("TempPass1", "TempPass1")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("different");

        when(passwordEncoder.encode("NewPass123")).thenReturn("encoded-new");
        UserSummary summary = service.changeOwnPassword(ops, new ChangePasswordRequest("TempPass1", "NewPass123"));

        assertThat(ops.getPassword()).isEqualTo("encoded-new");
        assertThat(ops.getMustChangePassword()).isFalse();
        assertThat(summary.mustChangePassword()).isFalse();
        verify(userRepository).save(ops);
    }

    @Test
    void resolveRequestSetsTempPasswordForcesChangeAndMarksResolved() {
        User superAdmin = buildUser(Role.SUPER_ADMIN, true, false);
        User ops = buildUser(Role.OPS, true, false);
        UUID reqId = UUID.randomUUID();
        PasswordResetRequest req = PasswordResetRequest.builder()
                .id(reqId)
                .user(ops)
                .status(PasswordResetStatus.PENDING)
                .reason("Locked out")
                .build();

        when(resetRequests.findByIdWithUsers(reqId)).thenReturn(Optional.of(req));
        when(passwordEncoder.encode("TempReset99")).thenReturn("encoded-temp");

        PasswordResetRequestResponse res = service.resolveRequest(reqId, "TempReset99", superAdmin);

        assertThat(ops.getPassword()).isEqualTo("encoded-temp");
        assertThat(ops.getMustChangePassword()).isTrue();
        assertThat(req.getStatus()).isEqualTo(PasswordResetStatus.RESOLVED);
        assertThat(req.getResolvedBy()).isSameAs(superAdmin);
        assertThat(req.getResolvedAt()).isNotNull();
        assertThat(res.status()).isEqualTo(PasswordResetStatus.RESOLVED);
        assertThat(res.resolvedByEmail()).isEqualTo(superAdmin.getEmail());

        assertThatThrownBy(() -> service.resolveRequest(reqId, "AnotherTemp", superAdmin))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("PENDING");
    }

    @Test
    void rejectRequestUpdatesStatusWithoutChangingPassword() {
        User superAdmin = buildUser(Role.SUPER_ADMIN, true, false);
        User ops = buildUser(Role.OPS, true, false);
        UUID reqId = UUID.randomUUID();
        PasswordResetRequest req = PasswordResetRequest.builder()
                .id(reqId)
                .user(ops)
                .status(PasswordResetStatus.PENDING)
                .build();

        when(resetRequests.findByIdWithUsers(reqId)).thenReturn(Optional.of(req));
        PasswordResetRequestResponse res = service.rejectRequest(reqId, superAdmin);

        assertThat(res.status()).isEqualTo(PasswordResetStatus.REJECTED);
        assertThat(ops.getPassword()).isEqualTo("encoded-old");
        assertThat(ops.getMustChangePassword()).isFalse();
        assertThat(req.getResolvedBy()).isSameAs(superAdmin);
        assertThat(req.getResolvedAt()).isNotNull();
    }

    @Test
    void resetUserPasswordForcesChangeAndResolvesPendingRequests() {
        User superAdmin = buildUser(Role.SUPER_ADMIN, true, false);
        User ops = buildUser(Role.OPS, true, false);
        PasswordResetRequest pending = PasswordResetRequest.builder()
                .id(UUID.randomUUID())
                .user(ops)
                .status(PasswordResetStatus.PENDING)
                .build();

        when(userRepository.findById(ops.getId())).thenReturn(Optional.of(ops));
        when(passwordEncoder.encode("DirectTemp88")).thenReturn("encoded-direct");
        when(resetRequests.findByUserIdAndStatus(ops.getId(), PasswordResetStatus.PENDING))
                .thenReturn(List.of(pending));

        UserSummary res = service.resetUserPassword(ops.getId(), "DirectTemp88", superAdmin);

        assertThat(res.mustChangePassword()).isTrue();
        assertThat(ops.getPassword()).isEqualTo("encoded-direct");
        assertThat(pending.getStatus()).isEqualTo(PasswordResetStatus.RESOLVED);
        assertThat(pending.getResolvedBy()).isSameAs(superAdmin);

        UUID missingId = UUID.randomUUID();
        when(userRepository.findById(missingId)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.resetUserPassword(missingId, "DirectTemp88", superAdmin))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void dtoValidationEnforcesEmailAndPasswordLength() {
        assertThat(validator.validate(new ForgotPasswordRequest("not-an-email", null))).isNotEmpty();
        assertThat(validator.validate(new ChangePasswordRequest("old", "short"))).isNotEmpty();
        assertThat(validator.validate(new ResetPasswordRequest("short"))).isNotEmpty();
        assertThat(validator.validate(new ResetPasswordRequest("ValidTemp1"))).isEmpty();
    }
}
