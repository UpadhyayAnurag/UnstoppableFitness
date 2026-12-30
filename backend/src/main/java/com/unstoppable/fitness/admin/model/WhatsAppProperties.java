package com.unstoppable.fitness.admin.model;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app.whatsapp")
public record WhatsAppProperties(
        @DefaultValue("false") boolean enabled,
        String phoneNumberId,
        String accessToken,
        @DefaultValue("v25.0") String apiVersion,
        @DefaultValue("en") String language,
        @DefaultValue("template") String messageMode) {

    public boolean isTextMode() {
        return "text".equalsIgnoreCase(messageMode);
    }
}
