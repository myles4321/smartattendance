package com.smartattendance.dto;

import java.time.LocalDateTime;

/** A single present-student entry returned by the session report endpoint. */
public record AttendancePresentRecord(
        Long studentId,
        String name,
        String studentNumber,
        LocalDateTime checkInTime,
        String method
) {}
