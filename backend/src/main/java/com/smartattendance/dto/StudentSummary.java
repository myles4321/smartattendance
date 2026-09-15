package com.smartattendance.dto;

public record StudentSummary(
        Long id,
        String name,
        String studentId,
        String email,
        boolean hasFaceProfile
) {}
