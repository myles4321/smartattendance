package com.smartattendance.dto;

public record StudentDetailDto(
        Long   id,
        String name,
        String studentNumber,
        String email,
        Long   courseId,
        String courseName,
        String courseCode,
        boolean hasFaceProfile
) {}
