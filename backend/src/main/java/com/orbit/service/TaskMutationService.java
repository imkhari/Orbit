package com.orbit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbit.dto.request.*;
import com.orbit.dto.response.TaskResponse;
import com.orbit.exception.*;
import com.orbit.repository.TaskMutationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import java.util.UUID;

@Service @RequiredArgsConstructor
public class TaskMutationService {
    private final TaskOwnership ownership;
    private final TaskMutationRepository receipts;
    private final TaskService tasks;
    private final SubtaskService subtasks;
    private final ObjectMapper json;
    private final EntityManager entities;

    @Transactional(rollbackFor = Exception.class)
    public TaskResponse apply(UUID id, TaskMutationRequest request) {
        var task = ownership.requireForUpdate(id); // Missing/deleted tasks always win, including old receipts.
        UUID owner = ownership.account().getId();
        validateShape(request);
        try {
            String hash = AuthSessionService.hash(id + ":" + json.writeValueAsString(request));
            if (!receipts.reserve(owner, request.key(), id, hash)) {
                var receipt = receipts.receipt(owner, request.key());
                if (!id.toString().equals(receipt.taskId()) || !hash.equals(receipt.hash()) || receipt.result() == null) {
                    throw new InvalidInputException("Mã đồng bộ đã dùng cho thay đổi khác.");
                }
                return json.readValue(receipt.result(), TaskResponse.class);
            }
            if (task.getSyncVersion() != request.expectedVersion()) {
                throw new TaskMutationConflictException(TaskResponse.fromEntity(task));
            }
            if (request.kind() == TaskMutationRequest.Kind.SUBTASK && task.getSubtasks().stream()
                    .noneMatch(step -> step.getId().equals(request.subtaskId()))) {
                throw new TaskMutationConflictException("CHECKLIST_CHANGED", TaskResponse.fromEntity(task));
            }
            switch (request.kind()) {
                case UPDATE -> tasks.updateTask(id, request.update());
                case STATUS -> tasks.updateTaskStatus(id, new UpdateTaskStatusRequest(request.status()));
                case SUBTASK -> subtasks.setSubtaskCompletion(id, request.subtaskId(), request.completed());
            }
            entities.flush();
            var result = TaskResponse.fromEntity(task);
            receipts.complete(owner, request.key(), json.writeValueAsString(result));
            return result;
        } catch (JsonProcessingException impossible) { throw new IllegalStateException("Cannot encode task mutation receipt", impossible); }
    }

    private void validateShape(TaskMutationRequest request) {
        boolean valid = switch (request.kind()) {
            case UPDATE -> request.update() != null && request.status() == null && request.subtaskId() == null && request.completed() == null;
            case STATUS -> request.status() != null && request.update() == null && request.subtaskId() == null && request.completed() == null;
            case SUBTASK -> request.subtaskId() != null && request.completed() != null && request.update() == null && request.status() == null;
        };
        if (!valid) throw new InvalidInputException("Thay đổi gửi lên chưa hợp lệ.");
    }
}
