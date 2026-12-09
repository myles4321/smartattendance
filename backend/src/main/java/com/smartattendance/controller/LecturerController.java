package com.smartattendance.controller;

import com.smartattendance.dto.CourseSummary;
import com.smartattendance.dto.CreateSessionRequest;
import com.smartattendance.dto.OverrideRequest;
import com.smartattendance.dto.SessionDetailDto;
import com.smartattendance.dto.SessionReportDto;
import com.smartattendance.dto.SessionSummary;
import com.smartattendance.dto.StudentAnalyticsDto;
import com.smartattendance.dto.StudentSummary;
import com.smartattendance.service.AnalyticsService;
import com.smartattendance.export.ReportExporter;
import com.smartattendance.model.enums.SessionStatus;
import com.smartattendance.export.ReportExporterFactory;
import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Student;
import com.smartattendance.model.User;
import com.smartattendance.repository.AttendanceRecordRepository;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.FaceProfileRepository;
import com.smartattendance.repository.LecturerCourseAssignmentRepository;
import com.smartattendance.repository.StudentRepository;
import com.smartattendance.service.AttendanceSessionService;
import com.smartattendance.service.QRCodeService;
import com.smartattendance.service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/lecturer")
@RequiredArgsConstructor
public class LecturerController {

    private final LecturerCourseAssignmentRepository assignmentRepository;
    private final StudentRepository studentRepository;
    private final FaceProfileRepository faceProfileRepository;
    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final AttendanceSessionService sessionService;
    private final QRCodeService qrCodeService;
    private final ReportService reportService;
    private final ReportExporterFactory exporterFactory;
    private final AnalyticsService analyticsService;

    @GetMapping("/courses")
    public List<CourseSummary> getMyCourses(@AuthenticationPrincipal User lecturer) {
        return assignmentRepository.findByLecturerId(lecturer.getId()).stream()
                .map(a -> new CourseSummary(
                        a.getCourse().getId(),
                        a.getCourse().getName(),
                        a.getCourse().getCourseCode(),
                        null))
                .toList();
    }

    @GetMapping("/courses/{courseId}/students")
    public List<StudentSummary> getCourseStudents(
            @PathVariable Long courseId,
            @AuthenticationPrincipal User lecturer) {

        verifyLecturerOwnsCourse(lecturer.getId(), courseId);

        List<Student> students = studentRepository.findByCourseId(courseId);
        List<Long> studentIds = students.stream().map(Student::getId).toList();

        // Batch lookup - one query instead of one-per-student
        Set<Long> studentIdsWithProfile = studentIds.isEmpty()
                ? Set.of()
                : faceProfileRepository.findStudentIdsWithProfileIn(studentIds);

        return students.stream()
                .map(s -> new StudentSummary(
                        s.getId(),
                        s.getName(),
                        s.getStudentId(),
                        s.getEmail(),
                        studentIdsWithProfile.contains(s.getId())))
                .toList();
    }

    @GetMapping("/courses/{courseId}/sessions")
    public List<SessionSummary> getCourseSessions(
            @PathVariable Long courseId,
            @AuthenticationPrincipal User lecturer) {

        verifyLecturerOwnsCourse(lecturer.getId(), courseId);

        long totalEnrolled = studentRepository.countByCourseId(courseId);

        List<AttendanceSession> sessions =
                sessionRepository.findByCourseIdOrderByClassDateDesc(courseId);

        List<Long> sessionIds = sessions.stream()
                .map(AttendanceSession::getId)
                .toList();

        // Batch count - one GROUP BY query instead of one count-per-session
        Map<Long, Long> presentCountBySession = sessionIds.isEmpty()
                ? Map.of()
                : recordRepository.countBySessionIdIn(sessionIds).stream()
                        .collect(Collectors.toMap(
                                row -> (Long) row[0],
                                row -> (Long) row[1]));

        LocalDateTime now = LocalDateTime.now();
        return sessions.stream()
                .map(s -> {
                    // A session whose QR has expired but was never explicitly closed
                    // is effectively closed - treat it that way in the list view.
                    boolean effectivelyClosed = s.getStatus() == SessionStatus.CLOSED
                            || s.getExpiresAt().isBefore(now);
                    return new SessionSummary(
                            s.getId(),
                            s.getClassDate(),
                            effectivelyClosed ? SessionStatus.CLOSED.name() : SessionStatus.OPEN.name(),
                            presentCountBySession.getOrDefault(s.getId(), 0L).intValue(),
                            (int) totalEnrolled);
                })
                .toList();
    }

    // ── Session Management ───────────────────────────────────────────────────

    @PostMapping("/courses/{courseId}/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionDetailDto startSession(
            @PathVariable Long courseId,
            @RequestBody @Valid CreateSessionRequest request,
            @AuthenticationPrincipal User lecturer) {
        verifyLecturerOwnsCourse(lecturer.getId(), courseId);
        AttendanceSession session = sessionService.createSession(courseId, request.classDate(), lecturer.getId());
        return SessionDetailDto.from(session);
    }

    @GetMapping("/sessions/{sessionId}/qr")
    public ResponseEntity<byte[]> getSessionQrCode(
            @PathVariable Long sessionId,
            @AuthenticationPrincipal User lecturer) {
        AttendanceSession session = sessionService.getSession(sessionId, lecturer.getId());
        byte[] png = qrCodeService.generateQRCode(session.getQrToken());
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    @PostMapping("/sessions/{sessionId}/close")
    public SessionDetailDto closeSession(
            @PathVariable Long sessionId,
            @AuthenticationPrincipal User lecturer) {
        AttendanceSession session = sessionService.closeSession(sessionId, lecturer.getId());
        return SessionDetailDto.from(session);
    }

    @GetMapping("/sessions/{sessionId}")
    public SessionDetailDto getSession(
            @PathVariable Long sessionId,
            @AuthenticationPrincipal User lecturer) {
        AttendanceSession session = sessionService.getSession(sessionId, lecturer.getId());
        return SessionDetailDto.from(session);
    }

    @GetMapping("/sessions/{sessionId}/report")
    public SessionReportDto getSessionReport(
            @PathVariable Long sessionId,
            @AuthenticationPrincipal User lecturer) {
        return reportService.getReport(sessionId, lecturer.getId());
    }

    @PostMapping("/sessions/{sessionId}/override")
    public SessionReportDto overrideAttendance(
            @PathVariable Long sessionId,
            @RequestBody @Valid OverrideRequest request,
            @AuthenticationPrincipal User lecturer) {
        return reportService.override(sessionId, lecturer.getId(), request);
    }

    @GetMapping("/sessions/{sessionId}/export")
    public ResponseEntity<byte[]> exportSessionReport(
            @PathVariable Long sessionId,
            @RequestParam(defaultValue = "csv") String format,
            @AuthenticationPrincipal User lecturer) {

        SessionReportDto report = reportService.getReport(sessionId, lecturer.getId());

        ReportExporter exporter;
        try {
            exporter = exporterFactory.getExporter(format);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unknown export format '" + format + "'. Supported: csv, pdf");
        }

        byte[] data = exporter.export(report);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + exporter.filename(report) + "\"")
                .contentType(MediaType.parseMediaType(exporter.contentType()))
                .body(data);
    }

    @GetMapping("/courses/{courseId}/analytics")
    public List<StudentAnalyticsDto> getCourseAnalytics(
            @PathVariable Long courseId,
            @AuthenticationPrincipal User lecturer) {
        return analyticsService.getCourseAnalytics(courseId, lecturer.getId());
    }

    private void verifyLecturerOwnsCourse(Long lecturerId, Long courseId) {
        if (assignmentRepository.findByLecturerIdAndCourseId(lecturerId, courseId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not assigned to this course");
        }
    }
}
