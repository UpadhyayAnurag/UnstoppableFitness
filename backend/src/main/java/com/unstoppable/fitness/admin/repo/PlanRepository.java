package com.unstoppable.fitness.admin.repo;

import com.unstoppable.fitness.admin.model.Plan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface PlanRepository extends JpaRepository<Plan, UUID> {

    List<Plan> findByActiveTrueOrderByPriceAsc();
}
