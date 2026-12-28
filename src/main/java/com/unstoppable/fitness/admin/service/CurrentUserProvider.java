package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.repo.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Resolves the logged-in staff member.
 * Uses the authentication name (user's email).
 */
@Component
@RequiredArgsConstructor
public class CurrentUserProvider {

    private final UserRepository users;

    public User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            throw new BusinessException("No authenticated user");
        }
        return users.findByEmail(auth.getName())
                .orElseThrow(() -> new NotFoundException("Logged-in user"));
    }

    public UUID currentUserId() {
        return currentUser().getId();
    }
}
