package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.Subscription;
import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.enums.Role;

import java.util.UUID;

/** Safe user representation for UI/API responses (never exposes password). */
public record UserSummary(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String phone,
        Role role,
        boolean enabled,
        boolean mustChangePassword,
        String emergencyContact,
        boolean hasImage,
        String imageUrl,
        String thumbnailUrl,
        long createdAt) {

    public static UserSummary from(User u) {
        boolean isEnabled = (u.getRole() == Role.SUPER_ADMIN)
                || Boolean.TRUE.equals(u.getIsEnabled());
        boolean mustChangePassword = Boolean.TRUE.equals(u.getMustChangePassword());
        boolean hasImage = u.getImageKey() != null && !u.getImageKey().isBlank();
        String imageUrl = hasImage ? "/users/" + u.getId() + "/image" : null;
        String thumbnailUrl = (u.getThumbnailKey() != null && !u.getThumbnailKey().isBlank())
                ? "/users/" + u.getId() + "/thumbnail"
                : imageUrl;
        return new UserSummary(
                u.getId(),
                u.getEmail(),
                u.getFirstName(),
                u.getLastName(),
                u.getPhone(),
                u.getRole(),
                isEnabled,
                mustChangePassword,
                u.getClientProfile()==null ? null : u.getClientProfile().getEmergencyContact(),
                hasImage,
                imageUrl,
                thumbnailUrl,
                u.getCreatedAt());
    }
}
