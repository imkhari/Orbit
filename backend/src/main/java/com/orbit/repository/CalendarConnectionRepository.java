package com.orbit.repository;

import com.orbit.entity.CalendarConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface CalendarConnectionRepository extends JpaRepository<CalendarConnection, UUID> {
    List<CalendarConnection> findByEncryptedRefreshTokenIsNotNullAndRequiresReconnectFalse();
}
