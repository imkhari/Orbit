package com.orbit.dto.request;

import jakarta.validation.constraints.*;

public record StepRefinementRequest(
        @NotNull @Min(0) Long expectedVersion,
        @NotNull Reason reason,
        @Size(max = 1000) String context,
        @Pattern(regexp = "vi|en") String language) {
    public enum Reason { TOO_BIG, UNCLEAR, MISSING_RESOURCE }
    public boolean english() { return "en".equals(language); }
}
