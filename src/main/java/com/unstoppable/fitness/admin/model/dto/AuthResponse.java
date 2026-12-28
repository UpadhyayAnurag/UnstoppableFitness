package com.unstoppable.fitness.admin.model.dto;

import org.springframework.http.HttpStatusCode;

public record AuthResponse(
        long timestamp,
        String token,
        String message,
        HttpStatusCode httpStatusCode,
        UserSummary user,
        Long expiresAt) {

    public AuthResponse(long timestamp, String token, String message, HttpStatusCode httpStatusCode) {
        this(timestamp, token, message, httpStatusCode, null, null);
    }

    public AuthResponse(long timestamp, String token, String message, HttpStatusCode httpStatusCode, UserSummary user) {
        this(timestamp, token, message, httpStatusCode, user, null);
    }
}
