package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.PasswordResetRequest;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.enums.PasswordResetStatus;
import com.unstoppable.fitness.admin.model.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class PasswordDtos {

    private PasswordDtos() {
    }

    public record ForgotPasswordRequest(
            @NotBlank @Email String email,
            @Size(max = 500) String reason) {
    }

    public record ForgotPasswordResponse(String message) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 128) String newPassword) {
    }

    public record ResetPasswordRequest(
            @NotBlank @Size(min = 8, max = 128) String temporaryPassword) {
    }

    public record PasswordResetRequestResponse(
            UUID id,
            UUID userId,
            String userName,
            String userEmail,
            Role userRole,
            PasswordResetStatus status,
            String reason,
            Instant requestedAt,
            Instant resolvedAt,
            String resolvedByEmail) {

        public static PasswordResetRequestResponse from(PasswordResetRequest r) {
            User u = r.getUser();
            User resolver = r.getResolvedBy();
            return new PasswordResetRequestResponse(
                    r.getId(),
                    u.getId(),
                    u.getFirstName() + " " + u.getLastName(),
                    u.getEmail(),
                    u.getRole(),
                    r.getStatus(),
                    r.getReason(),
                    r.getRequestedAt(),
                    r.getResolvedAt(),
                    resolver != null ? resolver.getEmail() : null
            );
        }
    }
}
