package com.smartattendance.service;

import com.smartattendance.dto.AttendancePresentRecord;
import com.smartattendance.dto.SessionDetailDto;
import com.smartattendance.dto.SessionReportDto;
import com.smartattendance.model.AttendanceRecord;
import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Course;
import com.smartattendance.model.User;
import com.smartattendance.model.enums.SessionStatus;
import com.smartattendance.repository.AttendanceRecordRepository;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AttendanceSessionService {

    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final CourseRepository courseRepository;
    private final UserRepository userRepository;

    @Transactional
    public AttendanceSession createSession(Long courseId, LocalDate classDate, Long lecturerId) {
        // Prevent duplicate OPEN sessions for the same course on the same date
        sessionRepository.findByCourseIdAndClassDateAndStatus(courseId, classDate, SessionStatus.OPEN)
                .ifPresent(existing -> {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "An open session already exists for this course on this date");
                });

        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Course not found"));

        User lecturer = userRepository.findById(lecturerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lecturer not found"));

        AttendanceSession session = AttendanceSession.builder()
                .course(course)
                .createdBy(lecturer)
                .classDate(classDate)
                .qrToken(UUID.randomUUID().toString())
                .expiresAt(LocalDateTime.now().plusMinutes(15))
                .status(SessionStatus.OPEN)
                .build();

        return sessionRepository.save(session);
    }

    @Transactional
    public AttendanceSession closeSession(Long sessionId, Long lecturerId) {
        AttendanceSession session = sessionRepository.findByIdAndCreatedByIdWithCourse(sessionId, lecturerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Session not found or access denied"));

        session.setStatus(SessionStatus.CLOSED);
        return sessionRepository.save(session);
    }

    public AttendanceSession getSession(Long sessionId, Long lecturerId) {
        return sessionRepository.findByIdAndCreatedByIdWithCourse(sessionId, lecturerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Session not found or access denied"));
    }

    public SessionReportDto getReport(Long sessionId, Long lecturerId) {
        AttendanceSession session = sessionRepository.findByIdAndCreatedByIdWithCourse(sessionId, lecturerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Session not found or access denied"));

        List<AttendanceRecord> records = recordRepository.findBySessionIdWithStudent(sessionId);

        List<AttendancePresentRecord> present = records.stream()
                .map(r -> new AttendancePresentRecord(
                        r.getStudent().getId(),
                        r.getStudent().getName(),
                        r.getCheckInTime(),
                        r.getMethod().name()))
                .toList();

        SessionDetailDto sessionDto = SessionDetailDto.from(session);
        return new SessionReportDto(sessionDto, present);
    }
}
