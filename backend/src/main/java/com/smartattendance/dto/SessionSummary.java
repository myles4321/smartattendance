package com.smartattendance.dto;

import java.time.LocalDate;

public record SessionSummary(
        Long id,
        LocalDate classDate,
        String status,
        int presentCount,
        int totalEnrolled
) {}
