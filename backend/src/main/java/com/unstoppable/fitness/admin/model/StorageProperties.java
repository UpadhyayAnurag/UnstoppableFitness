package com.unstoppable.fitness.admin.model;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String provider,
        Local local,
        Thumbnail thumbnail,
        long maxFileSizeBytes) {

    public StorageProperties {
        if (provider == null || provider.isBlank()) {
            provider = "local";
        }
        if (local == null) {
            local = new Local("uploads");
        }
        if (thumbnail == null) {
            thumbnail = new Thumbnail(240, 240, 0.85);
        }
        if (maxFileSizeBytes <= 0) {
            maxFileSizeBytes = 5L * 1024 * 1024;
        }
    }

    public record Local(String rootDir) {
        public Local {
            if (rootDir == null || rootDir.isBlank()) {
                rootDir = "uploads";
            }
        }
    }

    public record Thumbnail(int width, int height, double quality) {
        public Thumbnail {
            if (width <= 0) width = 240;
            if (height <= 0) height = 240;
            if (quality <= 0 || quality > 1.0) quality = 0.85;
        }
    }
}
