package com.unstoppable.fitness.admin.controller;

import com.unstoppable.fitness.admin.model.dto.PaymentDtos.PaymentResponse;
import com.unstoppable.fitness.admin.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Staff only. Under server.servlet.context-path=/api/v1 -> /api/v1/clients/{clientId}/payments and /api/v1/payments/late
 */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','OPS')")
public class PaymentController {

    private final PaymentService service;

    /** Full payment history of one client (clientId is the user id). */
    @GetMapping("/clients/{clientId}/payments")
    public Page<PaymentResponse> history(@PathVariable UUID clientId,
                                         @PageableDefault(size = 20) Pageable pageable) {
        return service.historyForClient(clientId, pageable);
    }

    /** Who paid late, and by how many days, within a date range. */
    @GetMapping("/payments/late")
    public List<PaymentResponse> late(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.latePayments(from, to);
    }
}
