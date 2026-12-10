package com.orbit.service.impl;

import com.orbit.dto.request.BulkSubtasksRequest;
import com.orbit.dto.response.SubtaskResponse;
import com.orbit.dto.response.TaskResponse;
import com.orbit.entity.Subtask;
import com.orbit.entity.Task;
import com.orbit.exception.InvalidInputException;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

        Set<UUID> seenIds = new HashSet<>();
        for (var item : request.subtasks()) {
            if (item.estimatedMinutes() == null || item.estimatedMinutes() < 1 || item.estimatedMinutes() > 20) {
                throw new InvalidInputException("Mỗi bước nhỏ cần từ 1 đến 20 phút.");
            }
            if (item.id() != null && !seenIds.add(item.id())) {
                throw new InvalidInputException("Danh sách bước nhỏ chứa mã bước bị trùng.");
            }
        }

        Map<UUID, Subtask> existingById = new HashMap<>();
        for (Subtask existing : task.getSubtasks()) {
            if (existing.getId() != null) {
                existingById.put(existing.getId(), existing);
            }
        }

        int defaultOrder = 1;
        Set<UUID> keptIds = new HashSet<>();
        List<Subtask> newSubtasks = new ArrayList<>();
        for (BulkSubtasksRequest.SubtaskItemRequest item : request.subtasks()) {
            int order = item.stepOrder() != null ? item.stepOrder() : defaultOrder++;
            boolean completed = Boolean.TRUE.equals(item.isCompleted());
            Task.EnergyRequirement energy = item.energyLevel() != null ? item.energyLevel() : Task.EnergyRequirement.LOW;

            if (item.id() != null && existingById.containsKey(item.id())) {
                Subtask existing = existingById.get(item.id());
                existing.setTitle(item.title().trim());
                existing.setEstimatedMinutes(item.estimatedMinutes());
                existing.setEnergyLevel(energy);
                existing.setStepOrder(order);

                boolean wasCompleted = Boolean.TRUE.equals(existing.getIsCompleted());
                if (wasCompleted && existing.getCompletionXpAwarded() == null) {
                    existing.setCompletionXpAwarded(true);
                }
                if (completed) {
                    if (!wasCompleted) {
                        existing.setCompletedAt(Instant.now());
                        existing.setCompletionXpAwarded(true);
                    }
                } else {
                    existing.setCompletedAt(null);
                }
                existing.setIsCompleted(completed);
                keptIds.add(existing.getId());
            } else {
                Subtask subtask = Subtask.builder()
                        .task(task)
                        .title(item.title().trim())
                        .estimatedMinutes(item.estimatedMinutes())
                        .energyLevel(energy)
                        .stepOrder(order)
                        .isCompleted(completed)
                        .completedAt(completed ? Instant.now() : null)
                        .completionXpAwarded(completed)
                        .build();
                newSubtasks.add(subtask);
            }
        }

        task.getSubtasks().removeIf(step -> step.getId() == null || !keptIds.contains(step.getId()));
        task.getSubtasks().addAll(newSubtasks);
        task.getSubtasks().sort(Comparator.comparing(
                Subtask::getStepOrder, Comparator.nullsLast(Comparator.naturalOrder())));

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
