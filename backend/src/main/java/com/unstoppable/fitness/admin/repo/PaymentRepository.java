package com.unstoppable.fitness.admin.repo;

import com.unstoppable.fitness.admin.model.Payment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    @Query(value = """
            select p from Payment p
              join fetch p.client c
              join fetch c.user
            where c.id = :clientId
            order by p.paidOn desc, p.createdAt desc""",
            countQuery = "select count(p) from Payment p where p.client.id = :clientId")
    Page<Payment> findHistory(@Param("clientId") UUID clientId, Pageable pageable);

    @Query("""
            select p from Payment p
              join fetch p.client c
              join fetch c.user
            where p.paidOn is not null
              and p.paidOn > p.dueDate
              and p.paidOn between :from and :to
            order by p.paidOn desc, p.createdAt desc""")
    List<Payment> findLate(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
