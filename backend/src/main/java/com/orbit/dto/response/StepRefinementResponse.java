package com.orbit.dto.response;

import java.util.UUID;

public record StepRefinementResponse(TaskResponse task, UUID firstSubtaskId) {}
