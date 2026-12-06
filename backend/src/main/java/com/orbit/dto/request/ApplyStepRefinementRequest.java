package com.orbit.dto.request;

import com.orbit.entity.Task;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record ApplyStepRefinementRequest(
        @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,96}") String key,
        @NotNull @Min(0) Long expectedVersion,
        @NotNull @Size(min = 2, max = 3) List<@NotNull @Valid Step> steps) {
    public record Step(@NotBlank @Size(max = 255) String title,
                       @NotNull @Min(1) @Max(20) Integer estimatedMinutes,
                       @NotNull Task.EnergyRequirement energyLevel) {}
}
