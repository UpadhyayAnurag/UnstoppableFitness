package com.unstoppable.fitness.admin.notification;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.model.WhatsAppProperties;
import com.unstoppable.fitness.admin.model.dto.ReminderMessage;
import com.unstoppable.fitness.admin.model.enums.ReminderType;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class WhatsAppChannelTest {

    private WhatsAppChannel channelWith(String mode, MockRestServiceServer[] outServer) {
        WhatsAppProperties props = new WhatsAppProperties(
                true, "1529997986867362", "test-token", "v25.0", "en", mode);
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://graph.facebook.com/" + props.apiVersion())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + props.accessToken());
        outServer[0] = MockRestServiceServer.bindTo(builder).build();
        return new WhatsAppChannel(props, builder.build());
    }

    @Test
    void sendTextPostsExactWhatsAppTextPayload() {
        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        WhatsAppChannel channel = channelWith("text", serverRef);

        serverRef[0].expect(requestTo("https://graph.facebook.com/v25.0/1529997986867362/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-token"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.messaging_product").value("whatsapp"))
                .andExpect(jsonPath("$.to").value("919876543210"))
                .andExpect(jsonPath("$.type").value("text"))
                .andExpect(jsonPath("$.text.body").value("What can I help you with today?"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.test\"}]}", MediaType.APPLICATION_JSON));

        channel.sendText("+91 98765-43210", "What can I help you with today?");
        serverRef[0].verify();
    }

    @Test
    void sendReminderUsesTextPayloadWhenTextModeEnabled() {
        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        WhatsAppChannel channel = channelWith("text", serverRef);
        ReminderMessage msg = new ReminderMessage(
                ReminderType.BEFORE_2_DAYS, "Aarav Sharma", "Monthly Pro", LocalDate.of(2027, 1, 10));

        serverRef[0].expect(requestTo("https://graph.facebook.com/v25.0/1529997986867362/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.messaging_product").value("whatsapp"))
                .andExpect(jsonPath("$.to").value("919876543210"))
                .andExpect(jsonPath("$.type").value("text"))
                .andExpect(jsonPath("$.text.body").value(msg.toPlainText()))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.test2\"}]}", MediaType.APPLICATION_JSON));

        channel.send("919876543210", msg);
        serverRef[0].verify();
    }

    @Test
    void sendReminderUsesTemplatePayloadByDefault() {
        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        WhatsAppChannel channel = channelWith("template", serverRef);
        ReminderMessage msg = new ReminderMessage(
                ReminderType.ON_EXPIRY_DAY, "Aarav Sharma", "Monthly Pro", LocalDate.of(2027, 1, 10));

        serverRef[0].expect(requestTo("https://graph.facebook.com/v25.0/1529997986867362/messages"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.messaging_product").value("whatsapp"))
                .andExpect(jsonPath("$.to").value("919876543210"))
                .andExpect(jsonPath("$.type").value("template"))
                .andExpect(jsonPath("$.template.name").value("gym_expiry_today"))
                .andExpect(jsonPath("$.template.language.code").value("en"))
                .andExpect(jsonPath("$.template.components[0].parameters[0].text").value("Aarav Sharma"))
                .andRespond(withSuccess("{\"messages\":[{\"id\":\"wamid.test3\"}]}", MediaType.APPLICATION_JSON));

        channel.send("919876543210", msg);
        serverRef[0].verify();
    }

    @Test
    void sendTextRejectsBlankPhoneOrBlankBody() {
        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        WhatsAppChannel channel = channelWith("text", serverRef);

        assertThatThrownBy(() -> channel.sendText("   ", "Hello"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> channel.sendText("919876543210", "  "))
                .isInstanceOf(BusinessException.class);
    }
}
