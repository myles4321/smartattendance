package com.smartattendance.dto;

public record LecturerSummary(
        Long id,
        String name,
        String email,
        String status,
        String courseName,   // null if no assignment
        String courseCode    // null if no assignment
) {}
