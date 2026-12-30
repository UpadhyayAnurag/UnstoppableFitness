package com.unstoppable.fitness.admin.storage;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.StorageProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Supabase Storage implementation activated when {@code app.storage.provider=supabase}.
 * Uses the Supabase Storage REST API with a backend-only {@code service_role} key.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "supabase")
public class SupabaseStorageService implements StorageService {

    private final RestClient http;
    private final String bucket;

    @Autowired
    public SupabaseStorageService(StorageProperties properties) {
        StorageProperties.Supabase cfg = properties.supabase();
        if (cfg.url().isBlank()) {
            throw new IllegalStateException("SUPABASE_URL must be set when STORAGE_PROVIDER=supabase");
        }
        if (cfg.serviceRoleKey().isBlank()) {
            throw new IllegalStateException("SUPABASE_SERVICE_ROLE_KEY must be set when STORAGE_PROVIDER=supabase");
        }
        this.bucket = cfg.bucket();
        this.http = RestClient.builder()
                .baseUrl(cfg.url())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + cfg.serviceRoleKey())
                .defaultHeader("apikey", cfg.serviceRoleKey())
                .build();
    }

    SupabaseStorageService(RestClient http, String bucket) {
        this.http = http;
        this.bucket = bucket;
    }

    @Override
    public String store(String key, byte[] content, String contentType) {
        String safeKey = normalizeKey(key);
        MediaType mediaType = parseMediaType(contentType, safeKey);
        try {
            http.post()
                    .uri("/storage/v1/object/" + bucket + "/" + safeKey)
                    .contentType(mediaType)
                    .header("x-upsert", "true")
                    .body(content)
                    .retrieve()
                    .toBodilessEntity();
            return safeKey;
        } catch (RestClientResponseException e) {
            log.warn("Supabase Storage upload failed ({}) for {}: {}", e.getStatusCode(), safeKey, e.getResponseBodyAsString());
            throw e;
        }
    }

    @Override
    public StoredObject load(String key) {
        String safeKey = normalizeKey(key);
        try {
            ResponseEntity<byte[]> response = http.get()
                    .uri("/storage/v1/object/authenticated/" + bucket + "/" + safeKey)
                    .retrieve()
                    .toEntity(byte[].class);
            byte[] body = response.getBody();
            if (body == null) {
                throw new NotFoundException("Stored file not found: " + safeKey);
            }
            MediaType ct = response.getHeaders().getContentType();
            String contentType = (ct != null) ? ct.toString() : detectContentType(safeKey);
            return new StoredObject(body, contentType);
        } catch (RestClientResponseException e) {
            String errBody = e.getResponseBodyAsString();
            if (e.getStatusCode() == HttpStatus.NOT_FOUND
                    || (e.getStatusCode() == HttpStatus.BAD_REQUEST && errBody.contains("not_found"))
                    || errBody.contains("\"statusCode\":\"404\"")) {
                throw new NotFoundException("Stored file not found: " + safeKey);
            }
            log.warn("Supabase Storage download failed ({}) for {}: {}", e.getStatusCode(), safeKey, errBody);
            throw e;
        }
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        String safeKey;
        try {
            safeKey = normalizeKey(key);
        } catch (BusinessException e) {
            log.warn("Skipping delete for invalid storage key {}", key);
            return;
        }
        try {
            http.delete()
                    .uri("/storage/v1/object/" + bucket + "/" + safeKey)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.warn("Failed to delete Supabase stored file {}", safeKey, e);
        }
    }

    @Override
    public String provider() {
        return "supabase";
    }

    private static String normalizeKey(String key) {
        if (key == null || key.isBlank() || key.contains("..")) {
            throw new BusinessException("Invalid storage key.");
        }
        return key.replaceAll("^/+", "");
    }

    private static MediaType parseMediaType(String contentType, String key) {
        if (contentType != null && !contentType.isBlank()) {
            try {
                return MediaType.parseMediaType(contentType);
            } catch (Exception ignored) {
                // fallback below
            }
        }
        return MediaType.parseMediaType(detectContentType(key));
    }

    private static String detectContentType(String key) {
        String lower = key.toLowerCase();
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        return "application/octet-stream";
    }
}
