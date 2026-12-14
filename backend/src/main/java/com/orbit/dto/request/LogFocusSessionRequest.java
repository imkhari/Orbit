package com.orbit.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * DTO nhận thông tin phiên tập trung Pomodoro từ Client.
 */
public record LogFocusSessionRequest(
        UUID taskId,

        @NotNull(message = "Thời lượng phiên tập trung không được để trống")
        @Min(value = 1, message = "Thời lượng tối thiểu 1 phút")
        @Max(value = 180, message = "Thời lượng tối đa 180 phút")
        Integer durationMinutes,

        Boolean isCompleted,

        String clientSessionKey,
        java.time.Instant startedAt,
        java.time.Instant completedAt,
        @jakarta.validation.constraints.Size(max = 64) String timezone
) {
    public LogFocusSessionRequest(UUID taskId, Integer durationMinutes, Boolean isCompleted) {
        this(taskId, durationMinutes, isCompleted, null, null, null, null);
    }

    public LogFocusSessionRequest(UUID taskId, Integer durationMinutes, Boolean isCompleted, String key) {
        this(taskId, durationMinutes, isCompleted, key, null, null, null);
    }

    public LogFocusSessionRequest {
        if (isCompleted == null) {
            isCompleted = false;
        }
    }
}
