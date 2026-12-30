package com.unstoppable.fitness.admin.notification;

import com.unstoppable.fitness.admin.model.dto.ReminderMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Used while app.whatsapp.enabled is false (local development). Only writes to the log. */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "app.whatsapp", name = "enabled", havingValue = "false", matchIfMissing = true)
public class LogOnlyChannel implements MessageChannel {

    @Override
    public String name() {
        return "LOG";
    }

    @Override
    public void send(String phone, ReminderMessage m) {
        log.info("[reminder:{}] to {} -> {}", m.type(), phone, m.toPlainText());
    }

    @Override
    public void sendText(String phone, String text) {
        log.info("[text] to {} -> {}", phone, text);
    }
}
