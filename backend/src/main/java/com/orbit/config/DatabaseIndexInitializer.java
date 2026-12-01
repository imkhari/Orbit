package com.orbit.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Khởi tạo partial unique index để bảo vệ ràng buộc đơn nhiệm (WIP = 1).
 * Đảm bảo cấp độ Database ngăn chặn hoàn toàn Race Condition (TOCTOU).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DatabaseIndexInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS task_captures (
                owner_id VARCHAR(36) NOT NULL,
                capture_key VARCHAR(96) NOT NULL,
                task_id VARCHAR(36),
                PRIMARY KEY (owner_id, capture_key)
            )
            """);
        jdbcTemplate.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_google_subject ON users (google_subject)");
        try {
            jdbcTemplate.execute(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_user_single_active_doing " +
                "ON tasks (user_id) " +
                "WHERE status = 'DOING'"
            );
            log.info("Partial unique index 'idx_user_single_active_doing' verified.");
        } catch (Exception ex) {
            // Không ngắt ứng dụng khi chạy trên các hệ CSDL kiểm thử in-memory không hỗ trợ partial index
            log.info("Database index initializer note (partial unique index on DOING): {}", ex.getMessage());
        }
        try {
            jdbcTemplate.execute(
                "CREATE UNIQUE INDEX IF NOT EXISTS idx_focus_sessions_user_client_key " +
                "ON focus_sessions (user_id, client_session_key) " +
                "WHERE client_session_key IS NOT NULL"
            );
            log.info("Partial unique index 'idx_focus_sessions_user_client_key' verified.");
        } catch (Exception ex) {
            log.info("Database index initializer note (focus session idempotency): {}", ex.getMessage());
        }
    }
}
