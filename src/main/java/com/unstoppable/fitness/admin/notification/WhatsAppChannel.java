package com.unstoppable.fitness.admin.notification;

import com.unstoppable.fitness.admin.model.WhatsAppProperties;
import com.unstoppable.fitness.admin.model.dto.ReminderMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * WhatsApp Business Cloud API (Meta). Reminders are business-initiated, so they must use
 * pre-approved templates. Verify the payload against Meta's current documentation before go-live.
 */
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
        // Template body placeholders: {{1}} client name, {{2}} plan name, {{3}} expiry date
        Map<String, Object> body = Map.of(
                "messaging_product", "whatsapp",
                "to", phone.replaceAll("\\D", ""),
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

        http.post()
                .uri("/{phoneNumberId}/messages", props.phoneNumberId())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    private static Map<String, String> text(String value) {
        return Map.of("type", "text", "text", value);
    }
}
