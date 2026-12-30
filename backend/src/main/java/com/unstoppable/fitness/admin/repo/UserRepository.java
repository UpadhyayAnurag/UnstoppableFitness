package com.unstoppable.fitness.admin.repo;

import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);

    List<User> findByRole(Role role);
}
