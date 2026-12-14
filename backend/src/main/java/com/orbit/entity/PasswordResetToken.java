package com.orbit.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "password_reset_tokens")
@Getter @Setter @NoArgsConstructor
public class PasswordResetToken {
    @Id private UUID userId;
    @Column(nullable = false, length = 64) private String tokenHash;
    @Column(nullable = false) private String purpose;
    @Column(nullable = false) private Instant expiresAt;
    @Column(nullable = false) private Instant sentAt;
    private int attempts;
}
