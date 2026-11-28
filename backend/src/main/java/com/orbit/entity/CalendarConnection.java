package com.orbit.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "calendar_connections")
@Getter
@Setter
@NoArgsConstructor
public class CalendarConnection {
    @Id
    private UUID userId;
    @Column(nullable = false)
    private String googleSubject;
    @Column(nullable = false)
    private String calendarId;
    @Column(columnDefinition = "TEXT")
    private String encryptedRefreshToken;
    private Instant lastSyncedAt;
    private boolean requiresReconnect;
}
