package com.orbit.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.orbit.dto.request.*;
import com.orbit.dto.response.*;
import com.orbit.entity.Subtask;
import com.orbit.entity.Task;
import com.orbit.exception.*;
import com.orbit.repository.TaskMutationRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class StepRefinementService {
    private final TaskOwnership ownership;
    private final AIService ai;
    private final TaskMutationRepository receipts;
    private final ObjectMapper json;
    private final EntityManager entities;

    @Transactional(readOnly = true)
    public AIDecomposeResponse preview(UUID taskId, UUID stepId, StepRefinementRequest request) {
        Task task = ownership.require(taskId);
        checkVersion(task, request.expectedVersion());
        Subtask step = editableStep(task, stepId);
        return ai.refineStep(task, step, request);
    }

    @Transactional(rollbackFor = Exception.class)
    public StepRefinementResponse apply(UUID taskId, UUID stepId, ApplyStepRefinementRequest request) {
        Task task = ownership.requireForUpdate(taskId);
        UUID owner = ownership.account().getId();
        try {
            String hash = AuthSessionService.hash("REFINE:" + taskId + ":" + stepId + ":" + json.writeValueAsString(request));
            if (!receipts.reserve(owner, request.key(), taskId, hash)) {
                var receipt = receipts.receipt(owner, request.key());
                if (!taskId.toString().equals(receipt.taskId()) || !hash.equals(receipt.hash()) || receipt.result() == null)
                    throw new InvalidInputException("Mã đồng bộ đã dùng cho thay đổi khác.");
                return json.readValue(receipt.result(), StepRefinementResponse.class);
            }
            checkVersion(task, request.expectedVersion());
            Subtask target = editableStep(task, stepId);
            if (request.steps().get(0).estimatedMinutes() >= 5)
                throw new InvalidInputException("Bước đầu tiên cần từ 1 đến 4 phút.");
            List<Subtask> ordered = new ArrayList<>(task.getSubtasks());
            ordered.sort(Comparator.comparing(Subtask::getStepOrder).thenComparing(Subtask::getId));
            int index = ordered.indexOf(target);
            List<Subtask> replacements = request.steps().stream().map(item -> Subtask.builder()
                .task(task).title(item.title().trim()).estimatedMinutes(item.estimatedMinutes())
                .energyLevel(item.energyLevel()).isCompleted(false)
                // Reopened steps must not manufacture a new completion reward.
                .completionXpAwarded(Boolean.TRUE.equals(target.getCompletionXpAwarded())).build()).toList();
            ordered.remove(index);
            ordered.addAll(index, replacements);
            for (int i = 0; i < ordered.size(); i++) ordered.get(i).setStepOrder(i + 1);
            task.getSubtasks().remove(target);
            task.getSubtasks().addAll(replacements);
            task.setSyncVersion(task.getSyncVersion() + 1);
            entities.flush();
            var result = new StepRefinementResponse(TaskResponse.fromEntity(task), replacements.get(0).getId());
            receipts.complete(owner, request.key(), json.writeValueAsString(result));
            return result;
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Cannot encode step refinement receipt", failure);
        }
    }

    /** Read-only reconciliation after a lost ACK; never executes an uncommitted command. */
    @Transactional(readOnly = true)
    public StepRefinementResponse check(UUID taskId, UUID stepId, ApplyStepRefinementRequest request) {
        ownership.require(taskId);
        var receipt = receipts.findReceipt(ownership.account().getId(), request.key());
        if (receipt.isEmpty()) return null;
        try {
            String hash = AuthSessionService.hash("REFINE:" + taskId + ":" + stepId + ":" + json.writeValueAsString(request));
            if (!taskId.toString().equals(receipt.get().taskId()) || !hash.equals(receipt.get().hash()) || receipt.get().result() == null)
                throw new InvalidInputException("Mã đồng bộ đã dùng cho thay đổi khác.");
            return json.readValue(receipt.get().result(), StepRefinementResponse.class);
        } catch (JsonProcessingException failure) {
            throw new IllegalStateException("Cannot decode step refinement receipt", failure);
        }
    }

    private void checkVersion(Task task, long version) {
        if (task.getSyncVersion() != version) throw new TaskMutationConflictException(TaskResponse.fromEntity(task));
    }
    private Subtask editableStep(Task task, UUID id) {
        Subtask step = task.getSubtasks().stream().filter(item -> item.getId().equals(id)).findFirst()
            .orElseThrow(() -> new TaskMutationConflictException("CHECKLIST_CHANGED", TaskResponse.fromEntity(task)));
        if (task.getStatus() == Task.TaskStatus.DONE || Boolean.TRUE.equals(step.getIsCompleted()))
            throw new TaskMutationConflictException("STEP_COMPLETED", TaskResponse.fromEntity(task));
        return step;
    }
}
