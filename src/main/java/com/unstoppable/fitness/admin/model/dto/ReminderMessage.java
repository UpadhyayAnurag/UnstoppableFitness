package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.enums.ReminderType;

import java.time.LocalDate;

/** Channel-neutral content. Each channel decides how to render it. */
public record ReminderMessage(ReminderType type, String clientName, String planName, LocalDate expiryDate) {
}
