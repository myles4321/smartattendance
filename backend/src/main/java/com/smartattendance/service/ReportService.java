package com.smartattendance.service;

import com.smartattendance.dto.AbsentStudentDto;
import com.smartattendance.dto.AttendancePresentRecord;
import com.smartattendance.dto.OverrideRequest;
import com.smartattendance.dto.SessionDetailDto;
import com.smartattendance.dto.SessionReportDto;
import com.smartattendance.model.AttendanceRecord;
import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Student;
import com.smartattendance.model.enums.AttendanceMethod;
import com.smartattendance.repository.AttendanceRecordRepository;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final StudentRepository studentRepository;

    /**
     * Builds the full attendance report for a session.
     * Verifies the requesting lecturer owns the session before returning data.
     */
    @Transactional(readOnly = true)
    public SessionReportDto getReport(Long sessionId, Long lecturerId) {
        AttendanceSession session = findOwnedSession(sessionId, lecturerId);
        return buildReport(session);
    }

    /**
     * Applies a manual attendance override.
     *
     * <ul>
     *   <li>MARK_PRESENT — creates a MANUAL {@link AttendanceRecord} if one doesn't exist.</li>
     *   <li>MARK_ABSENT — deletes any existing record for this student in this session.</li>
     * </ul>
     *
     * Both operations are idempotent: calling them when the student is already in the
     * target state is a safe no-op.
     *
     * @return the updated report, reflecting the change
     */
    @Transactional
    public SessionReportDto override(Long sessionId, Long lecturerId, OverrideRequest request) {
        AttendanceSession session = findOwnedSession(sessionId, lecturerId);

        Student student = studentRepository.findById(request.studentId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Student not found"));

        if (!student.getCourse().getId().equals(session.getCourse().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Student is not enrolled in this course");
        }

        switch (request.action()) {
            case "MARK_PRESENT" -> {
                if (!recordRepository.existsBySessionIdAndStudentId(sessionId, student.getId())) {
                    recordRepository.save(AttendanceRecord.builder()
                            .session(session)
                            .student(student)
                            .method(AttendanceMethod.MANUAL)
                            .build());
                }
            }
            case "MARK_ABSENT" ->
                    recordRepository.deleteBySessionIdAndStudentId(sessionId, student.getId());
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unknown action '" + request.action() + "'. Use MARK_PRESENT or MARK_ABSENT");
        }

        return buildReport(session);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    private AttendanceSession findOwnedSession(Long sessionId, Long lecturerId) {
        return sessionRepository.findByIdAndCreatedByIdWithCourse(sessionId, lecturerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Session not found or access denied"));
    }

    /**
     * Assembles a {@link SessionReportDto} for the given session.
     * Must be called inside a transaction — course must already be eagerly loaded on the session.
     */
    private SessionReportDto buildReport(AttendanceSession session) {
        List<AttendanceRecord> records =
                recordRepository.findBySessionIdWithStudent(session.getId());

        Set<Long> presentStudentIds = records.stream()
                .map(r -> r.getStudent().getId())
                .collect(Collectors.toSet());

        List<AttendancePresentRecord> present = records.stream()
                .map(r -> new AttendancePresentRecord(
                        r.getStudent().getId(),
                        r.getStudent().getName(),
                        r.getStudent().getStudentId(),
                        r.getCheckInTime(),
                        r.getMethod().name()))
                .sorted(Comparator.comparing(AttendancePresentRecord::name))
                .toList();

        List<AbsentStudentDto> absent = studentRepository
                .findByCourseId(session.getCourse().getId())
                .stream()
                .filter(s -> !presentStudentIds.contains(s.getId()))
                .map(s -> new AbsentStudentDto(s.getId(), s.getName(), s.getStudentId()))
                .sorted(Comparator.comparing(AbsentStudentDto::name))
                .toList();

        return new SessionReportDto(SessionDetailDto.from(session), present, absent);
    }
}
