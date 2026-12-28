package com.unstoppable.fitness.admin.model;

import jakarta.persistence.*;
import lombok.*;

import java.util.UUID;

/**
 * Specific to client,
 * has mapping to User table.
 * Its primary key equals the User id via @MapsId.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = "user")
@EqualsAndHashCode(of = "id")
@Table(name = "client_profiles")
public class ClientProfile {

    @Id
    private UUID id;

    private String emergencyContact;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;
}
