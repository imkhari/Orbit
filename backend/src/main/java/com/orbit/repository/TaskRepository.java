package com.orbit.repository;

import com.orbit.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {

    /**
     * Đếm số lượng nhiệm vụ của một người dùng theo trạng thái cột Kanban.
     * Sử dụng để kiểm tra ràng buộc đơn nhiệm (WIP Limit = 1 ở cột DOING).
     */
    long countByUserIdAndStatus(UUID userId, Task.TaskStatus status);

    /**
     * Đếm tổng số lượng nhiệm vụ theo trạng thái khi không chỉ định người dùng.
     */
    long countByStatus(Task.TaskStatus status);

    /**
     * Lấy danh sách nhiệm vụ của người dùng theo thứ tự vị trí hiển thị.
     */
    List<Task> findByUserIdOrderByPositionAsc(UUID userId);

    Optional<Task> findByIdAndUserId(UUID taskId, UUID userId);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Task t where t.id = :taskId and t.user.id = :userId")
    Optional<Task> lockOwned(UUID taskId, UUID userId);

    @EntityGraph(attributePaths = "subtasks")
    List<Task> findByUserIdOrderByCreatedAtDesc(UUID userId);

    @EntityGraph(attributePaths = "subtasks")
    List<Task> findByUserIdAndStatusOrderByPositionAsc(UUID userId, Task.TaskStatus status);

    @EntityGraph(attributePaths = "subtasks")
    List<Task> findByUserIdAndBoardIdOrderByPositionAsc(UUID userId, UUID boardId);

    @EntityGraph(attributePaths = "subtasks")
    List<Task> findByUserIdAndBoardIdAndStatusOrderByPositionAsc(UUID userId, UUID boardId, Task.TaskStatus status);

    long countByBoardId(UUID boardId);

    Optional<Task> findFirstByUserIdAndStatus(UUID userId, Task.TaskStatus status);

    Optional<Task> findFirstByStatus(Task.TaskStatus status);

    List<Task> findByUserId(UUID userId);

    @Modifying
    @Query("""
        update Task t set t.deadline = :deadline, t.deadlineUpdatedAt = :updated, t.syncVersion = t.syncVersion + 1
        where t.id = :taskId and t.user.id = :userId and t.deadline = :previous
        """)
    int applyCalendarDeadline(UUID taskId, UUID userId, Instant previous, Instant deadline, Instant updated);

    long countByBoardIdAndStatus(UUID boardId, Task.TaskStatus status);

    List<Task> findByUserIdAndBoardIsNull(UUID userId);
}
