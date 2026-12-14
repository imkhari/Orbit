package com.orbit.repository;

import com.orbit.entity.FocusSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface FocusSessionRepository extends JpaRepository<FocusSession, UUID> {

    List<FocusSession> findByUserIdOrderByCreatedAtDesc(UUID userId);

    @Query("select f from FocusSession f where f.user.id = :userId and coalesce(f.completedAt, f.createdAt) >= :start "
        + "and coalesce(f.completedAt, f.createdAt) < :end order by coalesce(f.completedAt, f.createdAt) desc")
    List<FocusSession> findByUserIdAndCreatedAtBetweenOrderByCreatedAtDesc(UUID userId, Instant start, Instant end);

    Optional<FocusSession> findByUserIdAndClientSessionKey(UUID userId, String clientSessionKey);

    @Modifying(flushAutomatically = true)
    @Query("update FocusSession f set f.task = null where f.task.id = :taskId")
    int clearTaskReferenceByTaskId(@Param("taskId") UUID taskId);

    @Modifying(flushAutomatically = true)
    @Query("update FocusSession f set f.task = null where f.task.id in :taskIds")
    int clearTaskReferenceByTaskIds(@Param("taskIds") Collection<UUID> taskIds);
}
