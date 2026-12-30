package com.unstoppable.fitness.admin.storage;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.StorageProperties;
import com.unstoppable.fitness.admin.storage.StorageService.StoredObject;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class SupabaseStorageServiceTest {

    private SupabaseStorageService serviceWith(MockRestServiceServer[] outServer) {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("https://demo.supabase.co")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer test-service-key")
                .defaultHeader("apikey", "test-service-key");
        outServer[0] = MockRestServiceServer.bindTo(builder).build();
        return new SupabaseStorageService(builder.build(), "user-images");
    }

    @Test
    void storeUploadsToSupabaseObjectEndpointWithUpsert() {
        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        SupabaseStorageService service = serviceWith(serverRef);
        byte[] payload = new byte[]{1, 2, 3, 4};

        serverRef[0].expect(requestTo("https://demo.supabase.co/storage/v1/object/user-images/users/abc/photo.jpg"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-service-key"))
                .andExpect(header("apikey", "test-service-key"))
                .andExpect(header("x-upsert", "true"))
                .andExpect(content().contentType(MediaType.IMAGE_JPEG))
                .andExpect(content().bytes(payload))
                .andRespond(withSuccess("{\"Key\":\"user-images/users/abc/photo.jpg\"}", MediaType.APPLICATION_JSON));

        String key = service.store("users/abc/photo.jpg", payload, "image/jpeg");
        assertThat(key).isEqualTo("users/abc/photo.jpg");
        assertThat(service.provider()).isEqualTo("supabase");
        serverRef[0].verify();
    }

    @Test
    void loadFetchesAuthenticatedObjectAndMaps404ToNotFound() {
        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        SupabaseStorageService service = serviceWith(serverRef);
        byte[] expected = new byte[]{9, 8, 7};

        serverRef[0].expect(requestTo("https://demo.supabase.co/storage/v1/object/authenticated/user-images/users/abc/thumb.png"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-service-key"))
                .andExpect(header("apikey", "test-service-key"))
                .andRespond(withSuccess(expected, MediaType.IMAGE_PNG));

        StoredObject obj = service.load("users/abc/thumb.png");
        assertThat(obj.content()).isEqualTo(expected);
        assertThat(obj.contentType()).isEqualTo("image/png");
        serverRef[0].verify();

        serverRef[0].reset();
        serverRef[0].expect(requestTo("https://demo.supabase.co/storage/v1/object/authenticated/user-images/users/abc/missing.png"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"statusCode\":\"404\",\"error\":\"not_found\",\"message\":\"Object not found\"}"));

        assertThatThrownBy(() -> service.load("users/abc/missing.png"))
                .isInstanceOf(NotFoundException.class);
        serverRef[0].verify();
    }

    @Test
    void deleteSendsDeleteRequestAndIgnoresErrors() {
        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        SupabaseStorageService service = serviceWith(serverRef);

        serverRef[0].expect(requestTo("https://demo.supabase.co/storage/v1/object/user-images/users/abc/old.jpg"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer test-service-key"))
                .andRespond(withSuccess());

        service.delete("users/abc/old.jpg");
        serverRef[0].verify();
    }

    @Test
    void rejectsMissingConfigAndPathTraversal() {
        StorageProperties missingUrl = new StorageProperties(
                "supabase", null, new StorageProperties.Supabase("", "key", "user-images"), null, 1024);
        assertThatThrownBy(() -> new SupabaseStorageService(missingUrl))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SUPABASE_URL");

        StorageProperties missingKey = new StorageProperties(
                "supabase", null, new StorageProperties.Supabase("https://demo.supabase.co", "", "user-images"), null, 1024);
        assertThatThrownBy(() -> new SupabaseStorageService(missingKey))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SUPABASE_SERVICE_ROLE_KEY");

        MockRestServiceServer[] serverRef = new MockRestServiceServer[1];
        SupabaseStorageService service = serviceWith(serverRef);
        assertThatThrownBy(() -> service.store("../escape.jpg", new byte[]{1}, "image/jpeg"))
                .isInstanceOf(BusinessException.class);
    }
}
