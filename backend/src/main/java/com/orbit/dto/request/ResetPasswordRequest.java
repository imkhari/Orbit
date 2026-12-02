package com.orbit.dto.request;
import jakarta.validation.constraints.*;
public record ResetPasswordRequest(@NotBlank @Email @Size(max = 254) String email,
    @NotBlank @Size(max = 128) String code,
    @NotBlank @Size(min = 8, max = 72) String password) {}
