package com.smartattendance.service;

import com.smartattendance.dto.StudentAnalyticsDto;
import com.smartattendance.model.Student;
import com.smartattendance.repository.AttendanceRecordRepository;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.LecturerCourseAssignmentRepository;
import com.smartattendance.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AnalyticsService {

    private static final double LOW_ATTENDANCE_THRESHOLD = 70.0;

    private final LecturerCourseAssignmentRepository assignmentRepository;
    private final StudentRepository studentRepository;
    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;

    @Transactional(readOnly = true)
    public List<StudentAnalyticsDto> getCourseAnalytics(Long courseId, Long lecturerId) {
        if (assignmentRepository.findByLecturerIdAndCourseId(lecturerId, courseId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this course");
        }

        int totalSessions = (int) sessionRepository.countByCourseId(courseId);

        List<Student> students = studentRepository.findByCourseId(courseId);
        if (students.isEmpty()) {
            return List.of();
        }

        Map<Long, Long> attendanceCountByStudent = recordRepository
                .countAttendancePerStudentForCourse(courseId)
                .stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Long) row[1]));

        return students.stream()
                .map(student -> {
                    int attended = attendanceCountByStudent
                            .getOrDefault(student.getId(), 0L).intValue();
                    double rate = totalSessions == 0
                            ? 0.0
                            : Math.round((attended * 100.0 / totalSessions) * 10.0) / 10.0;
                    return new StudentAnalyticsDto(
                            student.getId(),
                            student.getName(),
                            student.getStudentId(),
                            totalSessions,
                            attended,
                            rate,
                            rate < LOW_ATTENDANCE_THRESHOLD
                    );
                })
                .sorted(Comparator.comparing(StudentAnalyticsDto::studentName))
                .toList();
    }
}
