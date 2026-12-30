package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.model.dto.PaymentDtos.PaymentResponse;
import com.unstoppable.fitness.admin.repo.PaymentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Read side of payments. Payments are written by SubscriptionService in the same transaction as the subscription change. */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentRepository payments;

    @Transactional(readOnly = true)
    public Page<PaymentResponse> historyForClient(UUID clientId, Pageable pageable) {
        return payments.findHistory(clientId, pageable).map(PaymentResponse::from);
    }

    /** Payments received after their due date within the period, with days late on each. */
    @Transactional(readOnly = true)
    public List<PaymentResponse> latePayments(LocalDate from, LocalDate to) {
        return payments.findLate(from, to).stream().map(PaymentResponse::from).toList();
    }
}
