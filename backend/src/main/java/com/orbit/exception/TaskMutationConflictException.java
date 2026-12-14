package com.orbit.exception;
import com.orbit.dto.response.TaskResponse;
public class TaskMutationConflictException extends RuntimeException {
    private final TaskResponse task;
    private final String code;
    public TaskMutationConflictException(TaskResponse task) { this("STALE_VERSION", task); }
    public TaskMutationConflictException(String code, TaskResponse task) { this.code = code; this.task = task; }
    public String getCode() { return code; }
    public TaskResponse getTask() { return task; }
}
