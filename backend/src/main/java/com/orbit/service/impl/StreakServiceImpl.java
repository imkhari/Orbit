package com.orbit.service.impl;

import com.orbit.dto.response.StreakResponse;
import com.orbit.entity.StreakHistory;
import com.orbit.entity.User;
import com.orbit.exception.ResourceNotFoundException;
import com.orbit.repository.StreakHistoryRepository;
import com.orbit.repository.UserRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StreakServiceImpl implements StreakService {

    private static final int MAX_FREEZE_CREDITS = 2;

    private final StreakHistoryRepository streakHistoryRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StreakResponse getUserStreak(UUID userId) {
        return getUserStreak(userId, resolveToday());
    }

    @Transactional(rollbackFor = Exception.class)
    public StreakResponse getUserStreak(UUID userId, LocalDate today) {
        User user = resolveUser(userId);
        StreakHistory history = getOrCreateStreakHistory(user);
        String message = evaluateAndApplyFreezeShield(history, today);
        return StreakResponse.fromEntity(history, message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StreakResponse recordActivity(UUID userId, int xpReward) {
        return recordActivity(userId, xpReward, resolveToday());
    }

    @Transactional(rollbackFor = Exception.class)
    public StreakResponse recordActivity(UUID userId, int xpReward, LocalDate today) {
        User user = resolveUser(userId);
        StreakHistory history = getOrCreateStreakHistory(user);

        evaluateAndApplyFreezeShield(history, today);

        // 1. Cộng XP và tính toán lại level (Zero Penalty: không bao giờ trừ điểm)
        int validXp = Math.max(0, xpReward);
        history.setTotalXp(history.getTotalXp() + validXp);
        int newLevel = (int) Math.floor(Math.sqrt((double) history.getTotalXp() / 50.0)) + 1;
        history.setCurrentLevel(newLevel);

        // 2. Cập nhật chuỗi ngày theo ngày địa phương và tách biệt ngày hoạt động thật với ngày được khiên bảo vệ
        LocalDate lastActive = history.getLastActiveDate();
        LocalDate lastProtected = history.getLastProtectedDate();
        LocalDate covered = lastCoveredDate(history);

        if (lastActive != null && !today.isAfter(lastActive)) {
            // Đã có hoạt động thật trong ngày hôm nay (hoặc muộn hơn do đổi múi giờ lùi về phía Tây)
            log.info("User {} already active for date {}. XP rewarded: +{}", user.getId(), today, validXp);
        } else if (history.getCurrentStreak() > 0
                && history.getStreakState() != StreakHistory.StreakState.RESET
                && covered != null
                && (today.minusDays(1).equals(covered)
                    || (lastProtected != null && !today.isAfter(lastProtected) && lastActive != null && today.minusDays(1).equals(lastActive)))) {
            // Nối tiếp từ ngày hôm qua (hoạt động thật hoặc ngày được Khiên Đóng Băng bảo vệ)
            int newStreak = history.getCurrentStreak() + 1;
            history.setCurrentStreak(newStreak);

            // Cứ mỗi 3 ngày streak liên tiếp tặng 1 Khiên Đóng Băng (Tối đa sở hữu 2 khiên)
            int currentCredits = history.getFreezeCredits() != null ? history.getFreezeCredits() : 0;
            if (newStreak % 3 == 0 && currentCredits < MAX_FREEZE_CREDITS) {
                history.setFreezeCredits(currentCredits + 1);
                log.info("User {} earned 1 Streak Freeze Credit for 3-day continuous streak! Total credits: {}",
                        user.getId(), history.getFreezeCredits());
            }

            history.setLastActiveDate(today);
            history.setStreakState(StreakHistory.StreakState.ACTIVE);
        } else {
            // Chuỗi đầu tiên hoặc bắt đầu lại nhịp mới sau khi reset
            history.setCurrentStreak(1);
            history.setLastActiveDate(today);
            history.setStreakState(StreakHistory.StreakState.ACTIVE);
        }

        // Cập nhật kỷ lục chuỗi dài nhất
        if (history.getCurrentStreak() > history.getLongestStreak()) {
            history.setLongestStreak(history.getCurrentStreak());
        }

        history.setUpdatedAt(Instant.now());
        StreakHistory saved = streakHistoryRepository.save(history);

        String feedbackMsg = "Tuyệt vời! Bạn vừa nhận được +" + validXp + " XP! Chuỗi hiện tại: " + saved.getCurrentStreak() + " ngày 🔥";
        log.info("User {} recorded activity. Streak: {}, XP: {}, Level: {}",
                user.getId(), saved.getCurrentStreak(), saved.getTotalXp(), saved.getCurrentLevel());

        return StreakResponse.fromEntity(saved, feedbackMsg);
    }

    /**
     * Kiểm tra chu kỳ ngày và tự động tiêu thụ đúng số Khiên Đóng Băng theo số ngày bị bỏ lỡ (Edge Case 03 & 04).
     */
    String evaluateAndApplyFreezeShield(StreakHistory history, LocalDate today) {
        LocalDate lastActive = history.getLastActiveDate();

        if (lastActive == null) {
            return "Chào mừng bạn đến với Orbit! Hãy bắt đầu nhiệm vụ đầu tiên để nhóm ngọn lửa chuỗi ngày nhé! 🔥";
        }

        if (history.getCurrentStreak() <= 0 || history.getStreakState() == StreakHistory.StreakState.RESET) {
            return "🌸 Mừng bạn trở lại! Cuộc sống luôn cần những quãng nghỉ. Mọi nỗ lực cũ của bạn vẫn luôn ở đây.";
        }

        if (!today.isAfter(lastActive)) {
            return "Hôm nay bạn đã duy trì chuỗi thành công! Tiếp tục phát huy nhé! 🔥";
        }

        LocalDate covered = lastCoveredDate(history);
        if (covered != null && !today.isAfter(covered)) {
            return "🛡️ Khiên Đóng Băng đã tự động bảo vệ chuỗi ngày của bạn. Hãy làm một việc nhỏ hôm nay để tiếp tục nhé!";
        }

        long missedDays = covered != null ? ChronoUnit.DAYS.between(covered, today) - 1 : 0;
        if (missedDays <= 0) {
            if (history.getStreakState() == StreakHistory.StreakState.FROZEN) {
                return "🛡️ Khiên Đóng Băng đã tự động bảo vệ chuỗi ngày của bạn hôm qua. Hãy làm một việc nhỏ hôm nay để tiếp tục nhé!";
            }
            return "Hãy hoàn thành một nhiệm vụ nhỏ hôm nay để tiếp tục chuỗi ngày tuyệt vời nhé! 🌿";
        }

        int credits = history.getFreezeCredits() != null ? history.getFreezeCredits() : 0;
        if (missedDays <= credits) {
            // Mỗi khiên bảo vệ đúng 1 ngày bị bỏ lỡ, giữ nguyên lastActiveDate để tách biệt ngày hoạt động thật
            history.setFreezeCredits((int) (credits - missedDays));
            history.setStreakState(StreakHistory.StreakState.FROZEN);
            history.setLastProtectedDate(today.minusDays(1));
            history.setUpdatedAt(Instant.now());
            streakHistoryRepository.save(history);

            log.info("Edge Case 03 triggered: Consumed {} Streak Freeze Shield(s) for user ID {}. Remaining credits: {}",
                    missedDays, history.getUser().getId(), history.getFreezeCredits());

            return missedDays == 1
                    ? "🛡️ Khiên Đóng Băng đã tự động bảo vệ chuỗi ngày của bạn hôm qua. Hãy làm một việc nhỏ hôm nay để tiếp tục nhé!"
                    : "🛡️ Khiên Đóng Băng đã tự động bảo vệ " + missedDays + " ngày nghỉ vừa qua. Hãy làm một việc nhỏ hôm nay để tiếp tục nhé!";
        }

        // Edge Case 04: Số khiên không đủ bù số ngày vắng mặt -> Reset chuỗi về 0 nhưng giữ nguyên XP và kỷ lục
        history.setFreezeCredits(0);
        history.setStreakState(StreakHistory.StreakState.RESET);
        history.setCurrentStreak(0);
        history.setUpdatedAt(Instant.now());
        streakHistoryRepository.save(history);

        log.info("Edge Case 04 triggered: Streak reset for user ID {} after {} missed days (available credits: {}). XP preserved: {}",
                history.getUser().getId(), missedDays, credits, history.getTotalXp());

        return "🌸 Mừng bạn trở lại! Cuộc sống luôn cần những quãng nghỉ. Mọi nỗ lực cũ của bạn vẫn luôn ở đây.";
    }

    private LocalDate lastCoveredDate(StreakHistory history) {
        LocalDate active = history.getLastActiveDate();
        LocalDate protectedDate = history.getLastProtectedDate();
        if (active == null) return protectedDate;
        if (protectedDate == null) return active;
        return protectedDate.isAfter(active) ? protectedDate : active;
    }

    private StreakHistory getOrCreateStreakHistory(User user) {
        return streakHistoryRepository.findByUserId(user.getId()).orElseGet(() ->
            streakHistoryRepository.save(StreakHistory.builder()
                .user(user)
                .currentStreak(0)
                .longestStreak(0)
                .freezeCredits(1) // Mặc định sở hữu 1 Khiên Đóng Băng
                .streakState(StreakHistory.StreakState.ACTIVE)
                .totalXp(0)
                .currentLevel(1)
                .updatedAt(Instant.now())
                .build()
            )
        );
    }

    private LocalDate resolveToday() {
        try {
            ServletRequestAttributes attrs = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs != null) {
                String tzHeader = attrs.getRequest().getHeader("X-Timezone-Offset");
                if (tzHeader != null && !tzHeader.isBlank()) {
                    ZoneId zoneId = ZoneId.of(tzHeader.trim());
                    return LocalDate.now(zoneId);
                }
            }
        } catch (Exception e) {
            log.debug("Could not parse timezone header, falling back to server date: {}", e.getMessage());
        }
        return LocalDate.now(ZoneId.systemDefault());
    }

    private User resolveUser(UUID userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("Tài khoản", userId));
    }
}
