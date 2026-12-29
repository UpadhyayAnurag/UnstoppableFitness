package com.unstoppable.fitness.admin.model;

import com.unstoppable.fitness.admin.model.enums.Role;
import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * Main actor of the system - holds all user types
 * */

@Entity
@Builder
@Table(name="users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PROTECTED)
@Data
public class User {

    @Id
    @GeneratedValue(strategy= GenerationType.AUTO)
    private UUID id;
    @Column(nullable = false, unique = true)
    private String email;
    private String password;
    private String firstName;
    private String lastName;
    @Enumerated(EnumType.STRING)
    @Column(nullable=false, length=20)
    private Role role;
    @Column(nullable=false, length=20, unique=true)
    private String phone;
    private Boolean isEnabled;
    private Boolean isAccountNonExpired;
    @Column(name = "must_change_password")
    private Boolean mustChangePassword;
    @Column(name = "image_key", length = 255)
    private String imageKey;
    @Column(name = "thumbnail_key", length = 255)
    private String thumbnailKey;
    private long createdAt;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL,
            fetch = FetchType.LAZY, orphanRemoval = true)
    private ClientProfile clientProfile;

    // helper to keep both sides in sync - User & ClientProfile
    public void setClientProfile(ClientProfile profile) {
        this.clientProfile = profile;
        if (profile != null) profile.setUser(this);
    }
}
