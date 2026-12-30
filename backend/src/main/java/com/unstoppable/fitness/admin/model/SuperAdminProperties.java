package com.unstoppable.fitness.admin.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
/**
 * Consumes Super Admin properties from Config file
 * and feeds it to SuperAdminInitializer
 * */

@ConfigurationProperties(prefix = "app.super-admin")
@Validated
public record SuperAdminProperties(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 12) String password) {
}
