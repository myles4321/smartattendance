package com.smartattendance.dto;

/** Per-student attendance analytics for a course. */
public record StudentAnalyticsDto(
        Long studentId,
        String studentName,
        String studentNumber,
        int totalSessions,
        int sessionsAttended,
        double attendanceRate,
        boolean lowAttendance
) {}
