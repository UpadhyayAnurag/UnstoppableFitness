package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.StorageProperties;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.UserSummary;
import com.unstoppable.fitness.admin.model.enums.Role;
import com.unstoppable.fitness.admin.repo.UserRepository;
import com.unstoppable.fitness.admin.storage.LocalStorageService;
import com.unstoppable.fitness.admin.storage.StorageService.StoredObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserImageServiceTest {

    @TempDir
    Path tempDir;

    @Mock
    private UserRepository userRepository;

    private LocalStorageService storageService;
    private UserImageService imageService;

    @BeforeEach
    void setUp() {
        StorageProperties props = new StorageProperties(
                "local",
                new StorageProperties.Local(tempDir.toString()),
                null,
                new StorageProperties.Thumbnail(240, 240, 0.85),
                5L * 1024 * 1024
        );
        storageService = new LocalStorageService(props);
        imageService = new UserImageService(userRepository, storageService, props);
    }

    private byte[] createTestImage(int width, int height, String format) throws IOException {
        BufferedImage img = new BufferedImage(width, height,
                "png".equals(format) ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.BLUE);
        g.fillRect(0, 0, width, height);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, format, out);
        return out.toByteArray();
    }

    private User buildUser(UUID id) {
        return User.builder()
                .id(id)
                .email("client@test.com")
                .firstName("Riya")
                .lastName("Verma")
                .phone("9876543210")
                .role(Role.CLIENT)
                .isEnabled(true)
                .isAccountNonExpired(true)
                .build();
    }

    @Test
    void uploadGeneratesThumbnailStoresBothAndReplacesOldFiles() throws IOException {
        UUID userId = UUID.randomUUID();
        User user = buildUser(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user));

        byte[] jpegBytes = createTestImage(800, 600, "jpg");
        MockMultipartFile first = new MockMultipartFile("file", "photo.jpg", "image/jpeg", jpegBytes);

        UserSummary summary = imageService.uploadImage(userId, first);
        assertThat(summary.hasImage()).isTrue();
        assertThat(summary.imageUrl()).isEqualTo("/users/" + userId + "/image");
        assertThat(summary.thumbnailUrl()).isEqualTo("/users/" + userId + "/thumbnail");

        String oldImageKey = user.getImageKey();
        String oldThumbKey = user.getThumbnailKey();

        StoredObject loadedOrig = imageService.loadOriginal(userId);
        StoredObject loadedThumb = imageService.loadThumbnail(userId);
        assertThat(loadedOrig.contentType()).isEqualTo("image/jpeg");
        assertThat(loadedThumb.contentType()).isEqualTo("image/jpeg");

        BufferedImage origImg = ImageIO.read(new ByteArrayInputStream(loadedOrig.content()));
        BufferedImage thumbImg = ImageIO.read(new ByteArrayInputStream(loadedThumb.content()));
        assertThat(origImg.getWidth()).isEqualTo(800);
        assertThat(origImg.getHeight()).isEqualTo(600);
        assertThat(thumbImg.getWidth()).isEqualTo(240);
        assertThat(thumbImg.getHeight()).isEqualTo(240);

        // Replace with PNG and verify old files are deleted
        byte[] pngBytes = createTestImage(500, 500, "png");
        MockMultipartFile second = new MockMultipartFile("file", "avatar.png", "image/png", pngBytes);
        imageService.uploadImage(userId, second);

        assertThat(imageService.loadThumbnail(userId).contentType()).isEqualTo("image/png");
        assertThatThrownBy(() -> storageService.load(oldImageKey)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> storageService.load(oldThumbKey)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void uploadRejectsEmptyUnsupportedCorruptAndOversizedFiles() {
        UUID userId = UUID.randomUUID();

        MockMultipartFile empty = new MockMultipartFile("file", "empty.jpg", "image/jpeg", new byte[0]);
        assertThatThrownBy(() -> imageService.uploadImage(userId, empty))
                .isInstanceOf(BusinessException.class);

        MockMultipartFile gif = new MockMultipartFile("file", "anim.gif", "image/gif", new byte[]{1, 2, 3});
        assertThatThrownBy(() -> imageService.uploadImage(userId, gif))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("JPEG and PNG");

        MockMultipartFile fakeJpg = new MockMultipartFile("file", "fake.jpg", "image/jpeg", "not-an-image".getBytes());
        assertThatThrownBy(() -> imageService.uploadImage(userId, fakeJpg))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("not a valid");

        byte[] tooBig = new byte[(5 * 1024 * 1024) + 1];
        MockMultipartFile big = new MockMultipartFile("file", "big.jpg", "image/jpeg", tooBig);
        assertThatThrownBy(() -> imageService.uploadImage(userId, big))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("maximum allowed size");
    }

    @Test
    void localStorageRejectsPathTraversal() {
        assertThatThrownBy(() -> storageService.store("../escape.jpg", new byte[]{1}, "image/jpeg"))
                .isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> storageService.load("../../etc/passwd"))
                .isInstanceOf(BusinessException.class);
    }
}
