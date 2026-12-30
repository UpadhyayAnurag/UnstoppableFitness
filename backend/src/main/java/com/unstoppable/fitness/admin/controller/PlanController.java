package com.unstoppable.fitness.admin.controller;

import com.unstoppable.fitness.admin.model.dto.PlanDtos.DiscountRequest;
import com.unstoppable.fitness.admin.model.dto.PlanDtos.PlanRequest;
import com.unstoppable.fitness.admin.model.dto.PlanDtos.PlanResponse;
import com.unstoppable.fitness.admin.service.PlanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Staff only. Under server.servlet.context-path=/api/v1 -> /api/v1/plans */
@RestController
@RequestMapping("/plans")
@RequiredArgsConstructor
public class PlanController {

    private final PlanService service;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','OPS')")
    public List<PlanResponse> list() {
        return service.listActive();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public PlanResponse create(@Valid @RequestBody PlanRequest req) {
        return service.create(req);
    }

    @PutMapping("/{id}/discount")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public PlanResponse setDiscount(@PathVariable UUID id, @Valid @RequestBody DiscountRequest req) {
        return service.setDiscount(id, req);
    }

    @PostMapping("/{id}/retire")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public PlanResponse retire(@PathVariable UUID id) {
        return service.retire(id);
    }
}
