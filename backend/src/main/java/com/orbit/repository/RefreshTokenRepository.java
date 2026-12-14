package com.orbit.repository;

import com.orbit.entity.RefreshToken;
import org.springframework.data.jpa.repository.*;
import java.time.Instant;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {
    boolean existsByIdAndUserIdAndExpiresAtAfter(UUID id, UUID userId, Instant now);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update RefreshToken r set r.tokenHash = :next where r.id = :id and r.tokenHash = :previous and r.expiresAt > :now")
    int rotate(UUID id, String previous, String next, Instant now);

    @Modifying
    @Query("delete from RefreshToken r where r.userId = :userId")
    void revokeAll(UUID userId);
}
