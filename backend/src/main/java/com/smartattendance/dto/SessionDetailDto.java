package com.smartattendance.dto;

import com.smartattendance.model.AttendanceSession;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record SessionDetailDto(
        Long id,
        Long courseId,
        LocalDate classDate,
        String status,
        String qrToken,
        LocalDateTime expiresAt,
        String courseName,
        String courseCode
) {
    /** Convenience factory - requires course to be eagerly loaded on the session. */
    public static SessionDetailDto from(AttendanceSession session) {
        return new SessionDetailDto(
                session.getId(),
                session.getCourse().getId(),
                session.getClassDate(),
                session.getStatus().name(),
                session.getQrToken(),
                session.getExpiresAt(),
                session.getCourse().getName(),
                session.getCourse().getCourseCode());
    }
}
