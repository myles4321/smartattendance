package com.smartattendance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for POST /api/lecturer/sessions/{id}/override.
 * action must be "MARK_PRESENT" or "MARK_ABSENT".
 */
public record OverrideRequest(
        @NotNull Long studentId,
        @NotBlank String action
) {}
