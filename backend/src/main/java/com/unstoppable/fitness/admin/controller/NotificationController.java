package com.unstoppable.fitness.admin.controller;

import com.unstoppable.fitness.admin.notification.MessageChannel;
import com.unstoppable.fitness.admin.notification.ReminderJob;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientResponseException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Staff-only endpoints to test message delivery and trigger reminder runs on demand.
 * Under server.servlet.context-path=/api/v1 -> /api/v1/notifications/...
 */
@RestController
@RequestMapping("/notifications")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class NotificationController {

    private final List<MessageChannel> channels;
    private final ReminderJob reminderJob;
    private final Clock clock;

    /**
     * Send a free-form text message through every active {@link MessageChannel}
     * (LogOnlyChannel when {@code app.whatsapp.enabled=false}, WhatsAppChannel when {@code true}).
     */
    @PostMapping("/test")
    public List<DeliveryResult> sendTestMessage(@Valid @RequestBody TestMessageRequest req) {
        String body = (req.message() == null || req.message().isBlank())
                ? "What can I help you with today?"
                : req.message().trim();

        return channels.stream().map(channel -> {
            try {
                channel.sendText(req.to(), body);
                return new DeliveryResult(channel.name(), req.to(), "SENT", null);
            } catch (RestClientResponseException e) {
                return new DeliveryResult(channel.name(), req.to(), "FAILED",
                        e.getStatusCode() + ": " + e.getResponseBodyAsString());
            } catch (Exception e) {
                return new DeliveryResult(channel.name(), req.to(), "FAILED", e.getMessage());
            }
        }).toList();
    }

    /**
     * Run the daily reminder job immediately for {@code date} (defaults to today).
     */
    @PostMapping("/reminders/run")
    public String runRemindersNow(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate target = (date != null) ? date : LocalDate.now(clock);
        reminderJob.runFor(target);
        return "Reminder job completed for " + target;
    }

    public record TestMessageRequest(@NotBlank String to, String message) {
    }

    public record DeliveryResult(String channel, String to, String status, String error) {
    }
}
