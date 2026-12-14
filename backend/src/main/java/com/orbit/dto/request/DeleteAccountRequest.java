package com.orbit.dto.request;
import jakarta.validation.constraints.*;
public record DeleteAccountRequest(@NotBlank @Size(max = 128) String code) {}
