package com.unstoppable.fitness.admin.controller;

import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.exception._UnknownError;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.ClientRegistrationRequest;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.PasswordResetRequestResponse;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ResetPasswordRequest;
import com.unstoppable.fitness.admin.model.dto.RegistrationResponse;
import com.unstoppable.fitness.admin.model.dto.UserRegistrationRequest;
import com.unstoppable.fitness.admin.model.dto.UserSummary;
import com.unstoppable.fitness.admin.model.enums.PasswordResetStatus;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.repo.UserRepository;
import com.unstoppable.fitness.admin.service.CurrentUserProvider;
import com.unstoppable.fitness.admin.service.PasswordService;
import com.unstoppable.fitness.admin.service.UserConstructorService;
import com.unstoppable.fitness.admin.service.UserImageService;
import com.unstoppable.fitness.admin.service.UserService;
import com.unstoppable.fitness.admin.storage.StorageService.StoredObject;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController {

    private final UserConstructorService userConstructorService;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final UserService userService;
    private final PasswordService passwordService;
    private final UserImageService userImageService;

    /**
     * List users for staff dashboards. OPS may list CLIENT users only.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','OPS')")
    public List<UserSummary> listUsers(@RequestParam(required = false) Role role) {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() == Role.OPS) {
            if (role != null && role != Role.CLIENT) {
                throw new AccessDeniedException("OPS users may only list CLIENT accounts");
            }
            return userService.findByRole(Role.CLIENT).stream().map(UserSummary::from).toList();
        }
        List<User> users = (role != null) ? userService.findByRole(role) : userRepository.findAll();
        return users.stream().map(UserSummary::from).toList();
    }

    /**
    * Only Super Admin is authorized to create an Admin
    * */
    @PostMapping("/admin")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<RegistrationResponse> createAdmin(@RequestBody User user) {
        User response = userConstructorService.buildAdmin(user);

        if (response!=null) {
            return ResponseEntity.ok(new RegistrationResponse(response.getCreatedAt(),
                    "Admin User Created Successfully", response.getId()));
        }
        throw new _UnknownError("Some error occurred - Unable to create User");
//        return ResponseEntity.of(Optional.of(new RegistrationResponse(System.currentTimeMillis(),
//                "Some error occurred - Unable to create User")));
    }

    /**
     * Super Admin & Admin both are authorized to create an ops user
     * */
    @PostMapping("/ops")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<RegistrationResponse> createOpsUser(@RequestBody UserRegistrationRequest user) {
        User response = userConstructorService.buildOpsUser(user);
        if (response!=null) {
            return ResponseEntity.ok(new RegistrationResponse(response.getCreatedAt(),
                    "Ops User Created Successfully", response.getId()));
        }
        throw new _UnknownError("Some error occurred - Unable to create User");
    }

    /**
    * Clients can be created by all
    * */
    @PostMapping("/client")
    public ResponseEntity<RegistrationResponse> createClient(@RequestBody ClientRegistrationRequest request) {
        User response = userConstructorService.buildClient(request);
        if (response!=null) {
            return ResponseEntity.ok(new RegistrationResponse(response.getCreatedAt(),
                    "Client Created Successfully", response.getId()));
        }
        throw new _UnknownError("Some error occurred - Unable to create User");
//        return ResponseEntity.of(Optional.of(new RegistrationResponse(System.currentTimeMillis(),
//                "Some error occurred - Unable to create User")));
    }

    /**
     * Super Admin only - Disable User based on id (UUID)
     */
    @PatchMapping("/{userId}/disable")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> disableUser(@PathVariable("userId") UUID userId) {
        userService.disableUser(userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Super Admin only - Enable User based on id (UUID)
     */
    @PatchMapping("/{userId}/enable")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> enableUser(@PathVariable("userId") UUID userId) {
        userService.enableUser(userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Super Admin only - List forgot-password requests (pending first by default).
     */
    @GetMapping("/password-reset-requests")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public List<PasswordResetRequestResponse> listPasswordResetRequests(
            @RequestParam(required = false) PasswordResetStatus status) {
        return passwordService.listRequests(status);
    }

    /**
     * Super Admin only - Reset password for a pending forgot-password request.
     * Sets mustChangePassword = true so the user must set a new password on next login.
     */
    @PostMapping("/password-reset-requests/{requestId}/reset")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PasswordResetRequestResponse resolvePasswordResetRequest(
            @PathVariable UUID requestId,
            @Valid @RequestBody ResetPasswordRequest req) {
        return passwordService.resolveRequest(requestId, req.temporaryPassword(), currentUserProvider.currentUser());
    }

    /**
     * Super Admin only - Reject a pending forgot-password request.
     */
    @PostMapping("/password-reset-requests/{requestId}/reject")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public PasswordResetRequestResponse rejectPasswordResetRequest(@PathVariable UUID requestId) {
        return passwordService.rejectRequest(requestId, currentUserProvider.currentUser());
    }

    /**
     * Super Admin only - Directly reset any user's password and require change on next login.
     */
    @PostMapping("/{userId}/reset-password")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public UserSummary resetUserPassword(
            @PathVariable UUID userId,
            @Valid @RequestBody ResetPasswordRequest req) {
        return passwordService.resetUserPassword(userId, req.temporaryPassword(), currentUserProvider.currentUser());
    }

    /**
     * Upload or replace a user's profile image. Generates a centered square thumbnail via Thumbnailator.
     */
    @PostMapping(value = "/{userId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','OPS')")
    public UserSummary uploadUserImage(
            @PathVariable UUID userId,
            @RequestParam("file") MultipartFile file) {
        User actor = currentUserProvider.currentUser();
        if (actor.getRole() == Role.OPS) {
            User target = userRepository.findById(userId)
                    .orElseThrow(() -> new NotFoundException("User " + userId));
            if (target.getRole() != Role.CLIENT) {
                throw new AccessDeniedException("OPS users may only update CLIENT images");
            }
        }
        return userImageService.uploadImage(userId, file);
    }

    /**
     * Serve the user's original uploaded image (authenticated staff only).
     */
    @GetMapping("/{userId}/image")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','OPS')")
    public ResponseEntity<byte[]> getUserImage(@PathVariable UUID userId) {
        StoredObject obj = userImageService.loadOriginal(userId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(obj.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .body(obj.content());
    }

    /**
     * Serve the user's generated thumbnail (authenticated staff only).
     */
    @GetMapping("/{userId}/thumbnail")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','OPS')")
    public ResponseEntity<byte[]> getUserThumbnail(@PathVariable UUID userId) {
        StoredObject obj = userImageService.loadThumbnail(userId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(obj.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .body(obj.content());
    }
}
