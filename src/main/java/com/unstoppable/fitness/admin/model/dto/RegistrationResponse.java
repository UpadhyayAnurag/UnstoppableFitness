package com.unstoppable.fitness.admin.model.dto;

import java.util.UUID;

public record RegistrationResponse(long timeCreated, String message, UUID id) {
    public RegistrationResponse(long timeCreated, String message) {
        this(timeCreated, message, null);
    }
}