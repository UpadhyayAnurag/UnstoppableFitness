package com.unstoppable.fitness.admin.repo;

import com.unstoppable.fitness.admin.model.PasswordResetRequest;
import com.unstoppable.fitness.admin.model.enums.PasswordResetStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PasswordResetRequestRepository extends JpaRepository<PasswordResetRequest, UUID> {

    boolean existsByUserIdAndStatus(UUID userId, PasswordResetStatus status);

    List<PasswordResetRequest> findByUserIdAndStatus(UUID userId, PasswordResetStatus status);

    @Query("""
            select r from PasswordResetRequest r
              join fetch r.user
              left join fetch r.resolvedBy
            where r.id = :id""")
    Optional<PasswordResetRequest> findByIdWithUsers(@Param("id") UUID id);

    @Query("""
            select r from PasswordResetRequest r
              join fetch r.user
              left join fetch r.resolvedBy
            where r.status = :status
            order by r.requestedAt desc""")
    List<PasswordResetRequest> findByStatusWithUsers(@Param("status") PasswordResetStatus status);

    @Query("""
            select r from PasswordResetRequest r
              join fetch r.user
              left join fetch r.resolvedBy
            order by case when r.status = 'PENDING' then 0 else 1 end, r.requestedAt desc""")
    List<PasswordResetRequest> findAllWithUsers();
}
