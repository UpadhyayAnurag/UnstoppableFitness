package com.unstoppable.fitness.admin.notification;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.model.WhatsAppProperties;
import com.unstoppable.fitness.admin.model.dto.ReminderMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Map;

/**
 * WhatsApp Business Cloud API (Meta).
 * Supports two delivery modes via {@code app.whatsapp.message-mode}:
 * <ul>
 *   <li>{@code template} (default, production): business-initiated reminders using pre-approved Meta templates.</li>
 *   <li>{@code text} (testing / 24h customer-service window): sends free-form text messages matching
 *       {@code { "messaging_product": "whatsapp", "to": "...", "type": "text", "text": { "body": "..." } }}.</li>
 * </ul>
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.whatsapp", name = "enabled", havingValue = "true")
public class WhatsAppChannel implements MessageChannel {

    private final WhatsAppProperties props;
    private final RestClient http;

    @Autowired
    public WhatsAppChannel(WhatsAppProperties props) {
        this(props, RestClient.builder()
                .baseUrl("https://graph.facebook.com/" + props.apiVersion())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + props.accessToken())
                .build());
    }

    WhatsAppChannel(WhatsAppProperties props, RestClient http) {
        this.props = props;
        this.http = http;
    }

    @Override
    public String name() {
        return "WHATSAPP";
    }

    @Override
    public void send(String phone, ReminderMessage m) {
        if (props.isTextMode()) {
            sendText(phone, m.toPlainText());
            return;
        }
        String recipient = normalizePhone(phone);
        // Template body placeholders: {{1}} client name, {{2}} plan name, {{3}} expiry date
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", recipient,
                "type", "template",
                "template", Map.of(
                        "name", m.type().templateName(),
                        "language", Map.of("code", props.language()),
                        "components", List.of(Map.of(
                                "type", "body",
                                "parameters", List.of(
                                        text(m.clientName()),
                                        text(m.planName()),
                                        text(m.expiryDate().toString()))))));
        postMessage(recipient, body);
    }

    @Override
    public void sendText(String phone, String textBody) {
        if (textBody == null || textBody.isBlank()) {
            throw new BusinessException("Message body cannot be empty.");
        }
        String recipient = normalizePhone(phone);
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", recipient,
                "type", "text",
                "text", Map.of("body", textBody));
        postMessage(recipient, body);
    }

    private void postMessage(String recipient, Map<String, Object> body) {
        try {
            String response = http.post()
                    .uri("/{phoneNumberId}/messages", props.phoneNumberId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);
            log.info("WhatsApp message sent to {}: {}", recipient, response);
        } catch (RestClientResponseException e) {
            log.warn("WhatsApp API error ({}) for {}: {}", e.getStatusCode(), recipient, e.getResponseBodyAsString());
            throw e;
        }
    }

    private static String normalizePhone(String phone) {
        String digits = phone == null ? "" : phone.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            throw new BusinessException("Recipient phone number must contain digits (with country code).");
        }
        return digits;
    }

    private static Map<String, String> text(String value) {
        return Map.of("type", "text", "text", value);
    }
}
