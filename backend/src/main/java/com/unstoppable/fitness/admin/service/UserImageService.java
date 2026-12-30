package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.StorageProperties;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.UserSummary;
import com.unstoppable.fitness.admin.repo.UserRepository;
import com.unstoppable.fitness.admin.storage.StorageService;
import com.unstoppable.fitness.admin.storage.StorageService.StoredObject;
import lombok.RequiredArgsConstructor;
import net.coobird.thumbnailator.Thumbnails;
import net.coobird.thumbnailator.geometry.Positions;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserImageService {

    private static final Map<String, String> ALLOWED_TYPES = Map.of(
            "image/jpeg", "jpg",
            "image/jpg", "jpg",
            "image/png", "png"
    );

    private final UserRepository userRepository;
    private final StorageService storageService;
    private final StorageProperties storageProperties;

    @Transactional
    public UserSummary uploadImage(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("Please select an image file to upload.");
        }
        long maxBytes = storageProperties.maxFileSizeBytes();
        if (file.getSize() > maxBytes) {
            throw new BusinessException("Image exceeds maximum allowed size of " + (maxBytes / (1024 * 1024)) + " MB.");
        }

        String rawContentType = file.getContentType();
        String normalizedType = rawContentType == null ? "" : rawContentType.toLowerCase().trim();
        String ext = ALLOWED_TYPES.get(normalizedType);
        if (ext == null) {
            throw new BusinessException("Only JPEG and PNG images are supported.");
        }
        String canonicalType = "png".equals(ext) ? "image/png" : "image/jpeg";

        byte[] originalBytes;
        BufferedImage decoded;
        try {
            originalBytes = file.getBytes();
            decoded = ImageIO.read(new ByteArrayInputStream(originalBytes));
        } catch (IOException e) {
            throw new BusinessException("Could not read the uploaded image.");
        }
        if (decoded == null) {
            throw new BusinessException("Uploaded file is not a valid JPEG or PNG image.");
        }

        byte[] thumbnailBytes = generateThumbnail(decoded, ext);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId));

        String oldImageKey = user.getImageKey();
        String oldThumbKey = user.getThumbnailKey();

        String token = UUID.randomUUID().toString();
        String newImageKey = "users/" + userId + "/" + token + "-original." + ext;
        String newThumbKey = "users/" + userId + "/" + token + "-thumb." + ext;

        storageService.store(newImageKey, originalBytes, canonicalType);
        try {
            storageService.store(newThumbKey, thumbnailBytes, canonicalType);
        } catch (RuntimeException e) {
            storageService.delete(newImageKey);
            throw e;
        }

        user.setImageKey(newImageKey);
        user.setThumbnailKey(newThumbKey);
        userRepository.save(user);

        storageService.delete(oldImageKey);
        storageService.delete(oldThumbKey);

        return UserSummary.from(user);
    }

    @Transactional(readOnly = true)
    public StoredObject loadOriginal(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId));
        if (user.getImageKey() == null || user.getImageKey().isBlank()) {
            throw new NotFoundException("No image uploaded for user " + userId);
        }
        return storageService.load(user.getImageKey());
    }

    @Transactional(readOnly = true)
    public StoredObject loadThumbnail(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("User " + userId));
        String key = (user.getThumbnailKey() != null && !user.getThumbnailKey().isBlank())
                ? user.getThumbnailKey()
                : user.getImageKey();
        if (key == null || key.isBlank()) {
            throw new NotFoundException("No image uploaded for user " + userId);
        }
        return storageService.load(key);
    }

    private byte[] generateThumbnail(BufferedImage source, String format) {
        StorageProperties.Thumbnail thumb = storageProperties.thumbnail();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            var builder = Thumbnails.of(source)
                    .size(thumb.width(), thumb.height())
                    .crop(Positions.CENTER)
                    .outputFormat(format);
            if ("jpg".equals(format)) {
                builder.outputQuality(thumb.quality());
            }
            builder.toOutputStream(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new BusinessException("Failed to generate image thumbnail.");
        }
    }
}
