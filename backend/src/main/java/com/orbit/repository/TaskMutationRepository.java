package com.orbit.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.UUID;

@Repository @RequiredArgsConstructor
public class TaskMutationRepository {
    private final JdbcTemplate jdbc;
    public boolean reserve(UUID owner, String key, UUID task, String hash) {
        return jdbc.update("insert into task_mutations (owner_id, mutation_key, task_id, payload_hash) values (?, ?, ?, ?) "
            + "on conflict (owner_id, mutation_key) do nothing", owner.toString(), key, task.toString(), hash) == 1;
    }
    public record Receipt(String taskId, String hash, String result) {}
    public java.util.Optional<Receipt> findReceipt(UUID owner, String key) {
        return jdbc.query("select task_id, payload_hash, result_json from task_mutations where owner_id = ? and mutation_key = ?",
            (row, index) -> new Receipt(row.getString(1), row.getString(2), row.getString(3)), owner.toString(), key).stream().findFirst();
    }
    public Receipt receipt(UUID owner, String key) {
        return jdbc.queryForObject("select task_id, payload_hash, result_json from task_mutations where owner_id = ? and mutation_key = ?",
            (row, index) -> new Receipt(row.getString(1), row.getString(2), row.getString(3)), owner.toString(), key);
    }
    public void complete(UUID owner, String key, String result) {
        jdbc.update("update task_mutations set result_json = ? where owner_id = ? and mutation_key = ?", result, owner.toString(), key);
    }
}
