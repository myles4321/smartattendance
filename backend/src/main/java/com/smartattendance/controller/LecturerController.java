package com.smartattendance.controller;

import com.smartattendance.dto.CourseSummary;
import com.smartattendance.dto.SessionSummary;
import com.smartattendance.dto.StudentSummary;
import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Student;
import com.smartattendance.model.User;
import com.smartattendance.repository.AttendanceRecordRepository;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.FaceProfileRepository;
import com.smartattendance.repository.LecturerCourseAssignmentRepository;
import com.smartattendance.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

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

    @GetMapping("/courses")
    public List<CourseSummary> getMyCourses(@AuthenticationPrincipal User lecturer) {
        return assignmentRepository.findByLecturerId(lecturer.getId()).stream()
                .map(a -> new CourseSummary(
                        a.getCourse().getId(),
                        a.getCourse().getName(),
                        a.getCourse().getCourseCode()))
                .toList();
    }

    @GetMapping("/courses/{courseId}/students")
    public List<StudentSummary> getCourseStudents(
            @PathVariable Long courseId,
            @AuthenticationPrincipal User lecturer) {

        verifyLecturerOwnsCourse(lecturer.getId(), courseId);

        List<Student> students = studentRepository.findByCourseId(courseId);
        List<Long> studentIds = students.stream().map(Student::getId).toList();

        // Batch lookup — one query instead of one-per-student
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

        // Batch count — one GROUP BY query instead of one count-per-session
        Map<Long, Long> presentCountBySession = sessionIds.isEmpty()
                ? Map.of()
                : recordRepository.countBySessionIdIn(sessionIds).stream()
                        .collect(Collectors.toMap(
                                row -> (Long) row[0],
                                row -> (Long) row[1]));

        return sessions.stream()
                .map(s -> new SessionSummary(
                        s.getId(),
                        s.getClassDate(),
                        s.getStatus().name(),
                        presentCountBySession.getOrDefault(s.getId(), 0L).intValue(),
                        (int) totalEnrolled))
                .toList();
    }

    // Throws 403 if the lecturer is not assigned to the given course
    private void verifyLecturerOwnsCourse(Long lecturerId, Long courseId) {
        if (assignmentRepository.findByLecturerIdAndCourseId(lecturerId, courseId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not assigned to this course");
        }
    }
}
