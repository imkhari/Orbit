package com.orbit.service.impl;

import com.orbit.dto.request.LogFocusSessionRequest;
import com.orbit.dto.response.FocusSessionResponse;
import com.orbit.entity.FocusSession;
import com.orbit.entity.Task;
import com.orbit.entity.User;
import com.orbit.exception.InvalidInputException;
import com.orbit.exception.ResourceNotFoundException;
import com.orbit.repository.FocusSessionRepository;
import com.orbit.repository.TaskRepository;
import com.orbit.repository.UserRepository;
import com.orbit.service.FocusSessionService;
import com.orbit.service.StreakService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FocusSessionServiceImpl implements FocusSessionService {

    private final FocusSessionRepository focusSessionRepository;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final StreakService streakService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FocusSessionResponse logSession(UUID userId, LogFocusSessionRequest request) {
        return logSession(userId, request, request.clientSessionKey());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FocusSessionResponse logSession(UUID userId, LogFocusSessionRequest request, String clientSessionKey) {
        User user = userRepository.lockById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Tài khoản", userId));
        String normalizedKey = normalizeSessionKey(clientSessionKey);

        if (normalizedKey != null) {
            Optional<FocusSession> existing = focusSessionRepository.findByUserIdAndClientSessionKey(user.getId(), normalizedKey);
            if (existing.isPresent()) {
                log.info("Idempotent replay for focus session key {} (user ID {}), preserving existing XP", normalizedKey, user.getId());
                return FocusSessionResponse.fromEntity(existing.get(), 0);
            }
        }

        Task task = null;
        if (request.taskId() != null) {
            task = taskRepository.findByIdAndUserId(request.taskId(), user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Việc", request.taskId()));
        }

        boolean completed = Boolean.TRUE.equals(request.isCompleted());
        Instant completedAt = completed ? validatedCompletion(request) : null;
        // Giữ nguyên quy tắc hiện hành: hoàn thành phiên >= 25 phút nhận +15 XP
        int earnedXp = (completed && request.durationMinutes() >= 25) ? 15 : 0;

        FocusSession session = FocusSession.builder()
                .user(user)
                .task(task)
                .durationMinutes(request.durationMinutes())
                .isCompleted(completed)
                .completedAt(completedAt)
                .createdAt(Instant.now())
                .clientSessionKey(normalizedKey)
                .earnedXp(earnedXp)
                .build();

        // The user row lock serializes same-account writes before the idempotency lookup.
        // The unique index remains the database-level backstop.
        FocusSession saved = focusSessionRepository.save(session);
        focusSessionRepository.flush();

        log.info("Logged focus session ID: {} for user ID: {} ({} mins, completed: {})",
                saved.getId(), user.getId(), request.durationMinutes(), completed);

        if (earnedXp > 0) {
            if (request.completedAt() == null) streakService.recordActivity(user.getId(), earnedXp);
            else streakService.recordActivity(user.getId(), earnedXp, completedAt.atZone(activityZone(request.timezone())).toLocalDate());
            log.info("Rewarded +15 XP to user ID {} for completing 25-minute Pomodoro session", user.getId());
        }

        return FocusSessionResponse.fromEntity(saved, earnedXp);
    }

    @Override
    public List<FocusSessionResponse> getTodaySessions(UUID userId) {
        User user = resolveUser(userId);
        ZoneId zone = resolveZoneId();
        LocalDate today = LocalDate.now(zone);
        Instant startOfDay = today.atStartOfDay(zone).toInstant();
        Instant endOfDay = today.plusDays(1).atStartOfDay(zone).toInstant();

        return focusSessionRepository.findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(user.getId(), startOfDay, endOfDay)
                .stream()
                .map(s -> FocusSessionResponse.fromEntity(s, resolveStoredXp(s)))
                .toList();
    }

    private Instant validatedCompletion(LogFocusSessionRequest request) {
        Instant now = Instant.now();
        if (request.completedAt() == null && request.startedAt() == null) return now; // Existing clients.
        Instant end = request.completedAt();
        Instant start = request.startedAt();
        if (end == null || start == null || end.isAfter(now.plusSeconds(60))
            || end.isBefore(now.minusSeconds(7 * 86400L)) || start.isAfter(end)
            || java.time.Duration.between(start, end).getSeconds() < request.durationMinutes() * 60L - 60
            || start.isBefore(end.minusSeconds(7 * 86400L))) {
            throw new InvalidInputException("Thời điểm phiên chưa hợp lệ. Hãy kiểm tra ngày giờ thiết bị.");
        }
        activityZone(request.timezone());
        return end;
    }

    private ZoneId activityZone(String timezone) {
        if (timezone == null || timezone.isBlank()) return resolveZoneId();
        try { return ZoneId.of(timezone); }
        catch (java.time.DateTimeException invalid) { throw new InvalidInputException("Múi giờ chưa hợp lệ."); }
    }

    private int resolveStoredXp(FocusSession session) {
        if (session.getEarnedXp() != null) {
            return session.getEarnedXp();
        }
        return Boolean.TRUE.equals(session.getIsCompleted()) && session.getDurationMinutes() >= 25 ? 15 : 0;
    }

    private String normalizeSessionKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            return null;
        }
        String trimmed = rawKey.trim();
        if (!trimmed.matches("[A-Za-z0-9_-]{1,96}")) {
            throw new InvalidInputException("Mã phiên tập trung không hợp lệ.");
        }
        return trimmed;
    }

    private ZoneId resolveZoneId() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                String tzHeader = attrs.getRequest().getHeader("X-Timezone-Offset");
                if (tzHeader != null && !tzHeader.isBlank()) {
                    return ZoneId.of(tzHeader.trim());
                }
            }
        } catch (Exception e) {
            log.debug("Could not parse timezone header, falling back to server zone: {}", e.getMessage());
        }
        return ZoneId.systemDefault();
    }

    private User resolveUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Tài khoản", userId));
    }
}
