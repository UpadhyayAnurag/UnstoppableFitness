package com.unstoppable.fitness.admin.storage;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.StorageProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
@Component
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalStorageService implements StorageService {

    private final Path rootDir;

    public LocalStorageService(StorageProperties properties) {
        this.rootDir = Path.of(properties.local().rootDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to initialize local storage directory: " + this.rootDir, e);
        }
    }

    @Override
    public String store(String key, byte[] content, String contentType) {
        Path target = resolveSafe(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
            return key;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write file to local storage: " + key, e);
        }
    }

    @Override
    public StoredObject load(String key) {
        Path target = resolveSafe(key);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new NotFoundException("Stored file not found: " + key);
        }
        try {
            byte[] bytes = Files.readAllBytes(target);
            String contentType = detectContentType(target);
            return new StoredObject(bytes, contentType);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read file from local storage: " + key, e);
        }
    }

    @Override
    public void delete(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        try {
            Path target = resolveSafe(key);
            Files.deleteIfExists(target);
        } catch (Exception e) {
            log.warn("Failed to delete local stored file {}", key, e);
        }
    }

    @Override
    public String provider() {
        return "local";
    }

    private Path resolveSafe(String key) {
        if (key == null || key.isBlank() || key.contains("..")) {
            throw new BusinessException("Invalid storage key.");
        }
        Path resolved = rootDir.resolve(key).normalize();
        if (!resolved.startsWith(rootDir)) {
            throw new BusinessException("Invalid storage key path.");
        }
        return resolved;
    }

    private String detectContentType(Path target) {
        String name = target.getFileName().toString().toLowerCase();
        if (name.endsWith(".png")) {
            return "image/png";
        }
        if (name.endsWith(".jpg") || name.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        try {
            String probed = Files.probeContentType(target);
            if (probed != null) {
                return probed;
            }
        } catch (IOException ignored) {
            // fallback below
        }
        return "application/octet-stream";
    }
}
