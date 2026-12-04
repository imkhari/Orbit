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
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "orbit.database.initialize-local-indexes", havingValue = "true", matchIfMissing = true)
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
        jdbcTemplate.execute("create table if not exists task_mutations (owner_id varchar(36) not null, mutation_key varchar(96) not null, task_id varchar(36) not null, payload_hash varchar(64) not null, result_json text, primary key (owner_id, mutation_key))");
        jdbcTemplate.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_google_subject ON users (google_subject)");
        // SQLite and PostgreSQL both support these indexes. Fail fast if an invariant cannot be installed.
        jdbcTemplate.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_user_single_active_doing ON tasks (user_id) WHERE status = 'DOING'");
        jdbcTemplate.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_focus_sessions_user_client_key ON focus_sessions (user_id, client_session_key) WHERE client_session_key IS NOT NULL");
        log.info("Local WIP and focus idempotency indexes verified.");
    }
}
