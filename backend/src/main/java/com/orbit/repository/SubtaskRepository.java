package com.orbit.repository;

import com.orbit.entity.Subtask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SubtaskRepository extends JpaRepository<Subtask, UUID> {

    @org.springframework.data.jpa.repository.Query("select count(s) from Subtask s where s.task.user.id = :owner "
        + "and s.isCompleted = true and s.completedAt >= :start and s.completedAt < :end")
    long countCompletedInPeriod(@org.springframework.data.repository.query.Param("owner") UUID owner,
        @org.springframework.data.repository.query.Param("start") java.time.Instant start,
        @org.springframework.data.repository.query.Param("end") java.time.Instant end);

    Optional<Subtask> findByIdAndTaskId(UUID id, UUID taskId);

    List<Subtask> findByTaskIdOrderByStepOrderAsc(UUID taskId);

    void deleteByTaskId(UUID taskId);

    long countByTaskId(UUID taskId);

    long countByTaskIdAndIsCompletedTrue(UUID taskId);
}
