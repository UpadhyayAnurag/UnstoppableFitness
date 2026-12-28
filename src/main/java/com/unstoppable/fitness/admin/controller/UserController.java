package com.unstoppable.fitness.admin.controller;

import com.unstoppable.fitness.admin.exception._UnknownError;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.ClientRegistrationRequest;
import com.unstoppable.fitness.admin.model.dto.RegistrationResponse;
import com.unstoppable.fitness.admin.model.dto.UserRegistrationRequest;
import com.unstoppable.fitness.admin.model.dto.UserSummary;
import com.unstoppable.fitness.admin.model.enums.Role;

import com.unstoppable.fitness.admin.repo.UserRepository;
import com.unstoppable.fitness.admin.service.CurrentUserProvider;
import com.unstoppable.fitness.admin.service.UserConstructorService;
import com.unstoppable.fitness.admin.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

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
                    "Admin User Created Successfully"));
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
                    "Ops User Created Successfully"));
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
                    "Client Created Successfully"));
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
}
