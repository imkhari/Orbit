package com.orbit.service.impl;

import com.orbit.dto.request.BulkSubtasksRequest;
import com.orbit.dto.response.SubtaskResponse;
import com.orbit.dto.response.TaskResponse;
import com.orbit.entity.Subtask;
import com.orbit.entity.Task;
import com.orbit.exception.ResourceNotFoundException;
import com.orbit.repository.SubtaskRepository;
import com.orbit.repository.TaskRepository;
import com.orbit.service.SubtaskService;
import com.orbit.service.TaskOwnership;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SubtaskServiceImpl implements SubtaskService {

    private final TaskRepository taskRepository;
    private final TaskOwnership ownership;
    private final SubtaskRepository subtaskRepository;
    private final com.orbit.service.StreakService streakService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TaskResponse saveBulkSubtasks(UUID taskId, BulkSubtasksRequest request) {
        Task task = ownership.requireForUpdate(taskId);

        log.info("Saving {} bulk subtasks for task ID: {}", request.subtasks().size(), taskId);

        for (var item : request.subtasks()) {
            if (item.estimatedMinutes() == null || item.estimatedMinutes() < 1 || item.estimatedMinutes() > 20) {
                throw new com.orbit.exception.InvalidInputException("Mỗi bước nhỏ cần từ 1 đến 20 phút.");
            }
        }

        // Xóa các bước cũ nếu có để thay thế bằng danh sách mới đã được người dùng phê duyệt
        task.getSubtasks().clear();

        int defaultOrder = 1;
        for (BulkSubtasksRequest.SubtaskItemRequest item : request.subtasks()) {
            boolean completed = Boolean.TRUE.equals(item.isCompleted());
            Subtask subtask = Subtask.builder()
                    .task(task)
                    .title(item.title().trim())
                    .estimatedMinutes(item.estimatedMinutes() != null ? item.estimatedMinutes() : 15)
                    .energyLevel(item.energyLevel() != null ? item.energyLevel() : Task.EnergyRequirement.LOW)
                    .stepOrder(item.stepOrder() != null ? item.stepOrder() : defaultOrder++)
                    .isCompleted(completed)
                    .completedAt(completed ? Instant.now() : null)
                    .completionXpAwarded(completed)
                    .build();

            task.getSubtasks().add(subtask);
        }

        task.setSyncVersion(task.getSyncVersion() + 1);
        Task savedTask = taskRepository.saveAndFlush(task);
        log.info("Bulk subtasks saved successfully for task ID: {}. Total subtasks: {}", taskId, savedTask.getSubtasks().size());

        return TaskResponse.fromEntity(savedTask);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SubtaskResponse toggleSubtask(UUID taskId, UUID subtaskId) {
        Task task = ownership.requireForUpdate(taskId);
        Subtask subtask = subtaskRepository.findByIdAndTaskId(subtaskId, taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Bước", subtaskId));
        return setCompletion(task, subtask, !Boolean.TRUE.equals(subtask.getIsCompleted()));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SubtaskResponse setSubtaskCompletion(UUID taskId, UUID subtaskId, boolean completed) {
        Task task = ownership.requireForUpdate(taskId);
        Subtask subtask = subtaskRepository.findByIdAndTaskId(subtaskId, taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Bước", subtaskId));
        return setCompletion(task, subtask, completed);
    }

    private SubtaskResponse setCompletion(Task task, Subtask subtask, boolean newCompleted) {
        boolean currentCompleted = Boolean.TRUE.equals(subtask.getIsCompleted());
        if (currentCompleted == newCompleted) return SubtaskResponse.fromEntity(subtask);
        task.setSyncVersion(task.getSyncVersion() + 1);
        if (currentCompleted && subtask.getCompletionXpAwarded() == null) {
            subtask.setCompletionXpAwarded(true);
        }

        boolean shouldAwardXp = newCompleted && !Boolean.TRUE.equals(subtask.getCompletionXpAwarded());
        if (shouldAwardXp) {
            subtask.setCompletionXpAwarded(true);
        }

        subtask.setIsCompleted(newCompleted);
        subtask.setCompletedAt(newCompleted ? Instant.now() : null);

        Subtask updated = subtaskRepository.save(subtask);
        log.info("Updated subtask ID: {} to isCompleted={}", subtask.getId(), newCompleted);

        // Quy tắc thưởng XP: Hoàn thành 1 vi bước nhận ngay +5 XP (Dopamine Ignition), mỗi bước chỉ cộng 1 lần
        if (shouldAwardXp && subtask.getTask() != null && subtask.getTask().getUser() != null) {
            streakService.recordActivity(subtask.getTask().getUser().getId(), 5);
        }

        return SubtaskResponse.fromEntity(updated);
    }

    @Override
    public List<SubtaskResponse> getSubtasksByTaskId(UUID taskId) {
        ownership.require(taskId);

        return subtaskRepository.findByTaskIdOrderByStepOrderAsc(taskId).stream()
                .map(SubtaskResponse::fromEntity)
                .toList();
    }
}
