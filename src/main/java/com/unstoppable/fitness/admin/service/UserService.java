package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.repo.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static java.util.Arrays.stream;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    public List<User> findByRole(Role role) {
        return userRepository.findByRole(role);
    }

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    @Transactional
    public void disableUser(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() ->
                new NotFoundException("No such user found")
        );
        user.setIsEnabled(false);
    }

    @Transactional
    public void enableUser(UUID userId) {
        User user = userRepository.findById(userId).orElseThrow(() ->
                new NotFoundException("No such user found")
        );
        user.setIsEnabled(true);
    }
}
