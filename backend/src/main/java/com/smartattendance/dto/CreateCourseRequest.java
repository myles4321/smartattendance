package com.smartattendance.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateCourseRequest(
        @NotBlank String name,
        @NotBlank String courseCode
) {}
