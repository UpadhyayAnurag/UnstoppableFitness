package com.unstoppable.fitness.admin.controller;

import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.ActivateRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.PauseRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.RenewRequest;
import com.unstoppable.fitness.admin.model.dto.SubscriptionDtos.SubscriptionResponse;
import com.unstoppable.fitness.admin.service.CurrentUserProvider;
import com.unstoppable.fitness.admin.service.SubscriptionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Staff only. There are no client-facing endpoints yet.
 * Under server.servlet.context-path=/api/v1 -> /api/v1/subscriptions/... and /api/v1/clients/{clientId}/subscriptions
 */
@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','OPS')")
public class SubscriptionController {

    private final SubscriptionService service;
    private final CurrentUserProvider currentUser;

    @PostMapping("/subscriptions/activate")
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriptionResponse activate(@Valid @RequestBody ActivateRequest req) {
        return service.activate(req, currentUser.currentUser());
    }

    @PostMapping("/subscriptions/renew")
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriptionResponse renew(@Valid @RequestBody RenewRequest req) {
        return service.renew(req, currentUser.currentUser());
    }

    @GetMapping("/subscriptions/paused")
    public List<SubscriptionResponse> paused() {
        return service.findPaused();
    }

    @PostMapping("/subscriptions/{id}/pause")
    public SubscriptionResponse pause(@PathVariable UUID id, @Valid @RequestBody PauseRequest req) {
        return service.pause(id, req.days());
    }

    @GetMapping("/subscriptions/expirable")
    public List<SubscriptionResponse> expirable() {
        return service.findExpirable();
    }

    @PostMapping("/subscriptions/{id}/expire")
    public SubscriptionResponse expire(@PathVariable UUID id) {
        return service.expire(id);
    }

    @GetMapping("/clients/{clientId}/subscriptions")
    public List<SubscriptionResponse> history(@PathVariable UUID clientId) {
        return service.historyForClient(clientId);
    }
}
