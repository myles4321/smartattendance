package com.smartattendance.dto;

/** An absent-student entry returned by the session report endpoint. */
public record AbsentStudentDto(
        Long studentId,
        String name,
        String studentNumber
) {}
