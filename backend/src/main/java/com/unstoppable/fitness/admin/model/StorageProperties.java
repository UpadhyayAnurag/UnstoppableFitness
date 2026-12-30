package com.unstoppable.fitness.admin.model;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.storage")
public record StorageProperties(
        String provider,
        Local local,
        Supabase supabase,
        Thumbnail thumbnail,
        long maxFileSizeBytes) {

    public StorageProperties(String provider, Local local, Thumbnail thumbnail, long maxFileSizeBytes) {
        this(provider, local, null, thumbnail, maxFileSizeBytes);
    }

    public StorageProperties {
        if (provider == null || provider.isBlank()) {
            provider = "local";
        }
        if (local == null) {
            local = new Local("uploads");
        }
        if (supabase == null) {
            supabase = new Supabase("", "", "Users_Image");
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

    public record Supabase(String url, String serviceRoleKey, String bucket) {
        public Supabase {
            url = (url == null) ? "" : url.trim().replaceAll("/+$", "");
            serviceRoleKey = (serviceRoleKey == null) ? "" : serviceRoleKey.trim();
            if (bucket == null || bucket.isBlank()) {
                bucket = "Users_Image";
            } else {
                bucket = bucket.trim();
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
