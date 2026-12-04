package com.orbit.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class TaskCaptureRepository {
    private final JdbcTemplate jdbc;

    public void deleteByOwner(UUID owner) {
        jdbc.update("DELETE FROM task_mutations WHERE owner_id = ?", owner.toString());
        jdbc.update("DELETE FROM task_captures WHERE owner_id = ?", owner.toString());
    }

    // A reservation without a task ID is a cancellation. It also fences late POSTs.
    public boolean reserve(UUID owner, String key) {
        return jdbc.update("""
            INSERT INTO task_captures (owner_id, capture_key) VALUES (?, ?)
            ON CONFLICT (owner_id, capture_key) DO NOTHING
            """, owner.toString(), key) == 1;
    }

    public UUID taskId(UUID owner, String key) {
        String id = jdbc.queryForObject(
            "SELECT task_id FROM task_captures WHERE owner_id = ? AND capture_key = ?",
            String.class, owner.toString(), key);
        return id == null ? null : UUID.fromString(id);
    }

    public void attach(UUID owner, String key, UUID taskId) {
        jdbc.update("UPDATE task_captures SET task_id = ? WHERE owner_id = ? AND capture_key = ?",
            taskId.toString(), owner.toString(), key);
    }

    public void clearTaskId(UUID owner, UUID taskId) {
        jdbc.update("DELETE FROM task_mutations WHERE owner_id = ? AND task_id = ?", owner.toString(), taskId.toString());
        jdbc.update("UPDATE task_captures SET task_id = NULL WHERE owner_id = ? AND task_id = ?",
            owner.toString(), taskId.toString());
    }

    public void clearTaskIds(UUID owner, Collection<UUID> taskIds) {
        for (UUID taskId : taskIds) {
            clearTaskId(owner, taskId);
        }
    }
}
