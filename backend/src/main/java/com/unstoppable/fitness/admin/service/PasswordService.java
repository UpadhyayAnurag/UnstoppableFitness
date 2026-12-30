package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.PasswordResetRequest;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ChangePasswordRequest;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ForgotPasswordRequest;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ForgotPasswordResponse;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.PasswordResetRequestResponse;
import com.unstoppable.fitness.admin.model.dto.UserSummary;
import com.unstoppable.fitness.admin.model.enums.PasswordResetStatus;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.repo.PasswordResetRequestRepository;
import com.unstoppable.fitness.admin.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PasswordService {

    public static final String GENERIC_FORGOT_MESSAGE =
            "If an account exists for that email, a password reset request has been sent to the Super Admin.";

    private final UserRepository userRepository;
    private final PasswordResetRequestRepository resetRequests;
    private final PasswordEncoder passwordEncoder;

    /**
     * Public forgot-password entry point. Always returns the same generic response so callers
     * cannot enumerate which emails exist or have pending requests.
     */
    @Transactional
    public ForgotPasswordResponse requestReset(ForgotPasswordRequest req) {
        String email = req.email().trim();
        userRepository.findByEmail(email).ifPresent(user -> {
            boolean enabled = user.getRole() == Role.SUPER_ADMIN
                    || user.getRole() == Role.ADMIN
                    || Boolean.TRUE.equals(user.getIsEnabled());
            if (!enabled) {
                return;
            }
            if (resetRequests.existsByUserIdAndStatus(user.getId(), PasswordResetStatus.PENDING)) {
                return;
            }
            String reason = (req.reason() == null || req.reason().isBlank()) ? null : req.reason().trim();
            resetRequests.save(PasswordResetRequest.builder()
                    .user(user)
                    .status(PasswordResetStatus.PENDING)
                    .reason(reason)
                    .build());
        });
        return new ForgotPasswordResponse(GENERIC_FORGOT_MESSAGE);
    }

    /**
     * Authenticated user changes their own password (used on first login, after a Super Admin
     * reset, or voluntarily). Clears {@code mustChangePassword}.
     */
    @Transactional
    public UserSummary changeOwnPassword(User user, ChangePasswordRequest req) {
        if (!passwordEncoder.matches(req.currentPassword(), user.getPassword())) {
            throw new BusinessException("Current password is incorrect.");
        }
        if (req.currentPassword().equals(req.newPassword())) {
            throw new BusinessException("New password must be different from your current password.");
        }
        user.setPassword(passwordEncoder.encode(req.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        return UserSummary.from(user);
    }

    @Transactional(readOnly = true)
    public List<PasswordResetRequestResponse> listRequests(PasswordResetStatus status) {
        List<PasswordResetRequest> list = (status != null)
                ? resetRequests.findByStatusWithUsers(status)
                : resetRequests.findAllWithUsers();
        return list.stream().map(PasswordResetRequestResponse::from).toList();
    }

    /**
     * Super Admin resolves a forgot-password request by setting a temporary password and
     * requiring the user to change it on their next login.
     */
    @Transactional
    public PasswordResetRequestResponse resolveRequest(UUID requestId, String temporaryPassword, User actor) {
        PasswordResetRequest request = resetRequests.findByIdWithUsers(requestId)
                .orElseThrow(() -> new NotFoundException("Password reset request " + requestId));
        if (request.getStatus() != PasswordResetStatus.PENDING) {
            throw new BusinessException("Only PENDING reset requests can be resolved (current status: " + request.getStatus() + ")");
        }

        User target = request.getUser();
        target.setPassword(passwordEncoder.encode(temporaryPassword));
        target.setMustChangePassword(true);
        userRepository.save(target);

        Instant now = Instant.now();
        request.setStatus(PasswordResetStatus.RESOLVED);
        request.setResolvedAt(now);
        request.setResolvedBy(actor);
        return PasswordResetRequestResponse.from(request);
    }

    /**
     * Super Admin rejects a pending forgot-password request without changing the password.
     */
    @Transactional
    public PasswordResetRequestResponse rejectRequest(UUID requestId, User actor) {
        PasswordResetRequest request = resetRequests.findByIdWithUsers(requestId)
                .orElseThrow(() -> new NotFoundException("Password reset request " + requestId));
        if (request.getStatus() != PasswordResetStatus.PENDING) {
            throw new BusinessException("Only PENDING reset requests can be rejected (current status: " + request.getStatus() + ")");
        }

        request.setStatus(PasswordResetStatus.REJECTED);
        request.setResolvedAt(Instant.now());
        request.setResolvedBy(actor);
        return PasswordResetRequestResponse.from(request);
    }

    /**
     * Super Admin directly resets a user's password and forces a change on next login.
     * Any pending reset requests for that user are marked RESOLVED as well.
     */
    @Transactional
    public UserSummary resetUserPassword(UUID userId, String temporaryPassword, User actor) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId));
        target.setPassword(passwordEncoder.encode(temporaryPassword));
        target.setMustChangePassword(true);
        userRepository.save(target);

        Instant now = Instant.now();
        List<PasswordResetRequest> pending = resetRequests.findByUserIdAndStatus(userId, PasswordResetStatus.PENDING);
        for (PasswordResetRequest req : pending) {
            req.setStatus(PasswordResetStatus.RESOLVED);
            req.setResolvedAt(now);
            req.setResolvedBy(actor);
        }
        return UserSummary.from(target);
    }
}
