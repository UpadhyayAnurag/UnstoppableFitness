package com.unstoppable.fitness.admin.storage;

/**
 * Storage abstraction so local disk can be swapped for S3, Supabase Storage, GCS, etc.
 * Implement this interface and activate via {@code app.storage.provider}.
 */
public interface StorageService {

    String store(String key, byte[] content, String contentType);

    StoredObject load(String key);

    void delete(String key);

    String provider();

    record StoredObject(byte[] content, String contentType) {
    }
}
