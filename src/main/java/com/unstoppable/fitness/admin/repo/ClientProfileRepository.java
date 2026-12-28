package com.unstoppable.fitness.admin.repo;

import com.unstoppable.fitness.admin.model.ClientProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ClientProfileRepository extends JpaRepository<ClientProfile, UUID> {

}
