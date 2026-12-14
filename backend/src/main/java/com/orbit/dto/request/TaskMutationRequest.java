package com.orbit.dto.request;

import com.orbit.entity.Task;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;

public record TaskMutationRequest(
    @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,96}") String key,
    @NotNull @Min(0) Long expectedVersion,
    @NotNull Kind kind,
    @Valid UpdateTaskRequest update,
    Task.TaskStatus status,
    UUID subtaskId,
    Boolean completed
) {
    public enum Kind { UPDATE, STATUS, SUBTASK }
}
