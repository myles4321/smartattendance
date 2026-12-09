package com.smartattendance.controller;

import com.smartattendance.dto.CourseSummary;
import com.smartattendance.dto.CreateCourseRequest;
import com.smartattendance.dto.InviteRequest;
import com.smartattendance.dto.InviteResponse;
import com.smartattendance.dto.LecturerSummary;
import com.smartattendance.dto.StudentDetailDto;
import com.smartattendance.model.Course;
import com.smartattendance.model.LecturerCourseAssignment;
import com.smartattendance.model.enums.UserRole;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.LecturerCourseAssignmentRepository;
import com.smartattendance.repository.StudentRepository;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.service.AdminStudentService;
import com.smartattendance.service.InviteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final StudentRepository studentRepository;
    private final LecturerCourseAssignmentRepository assignmentRepository;
    private final InviteService inviteService;
    private final AdminStudentService adminStudentService;

    // ── Dashboard ──────────────────────────────────────────────────────────────

    @GetMapping("/dashboard")
    public Map<String, Long> dashboard() {
        return Map.of(
                "lecturerCount", userRepository.countByRole(UserRole.LECTURER),
                "courseCount",   courseRepository.count(),
                "studentCount",  studentRepository.count()
        );
    }

    // ── Lecturers ──────────────────────────────────────────────────────────────

    @PostMapping("/lecturers/invite")
    public InviteResponse inviteLecturer(@Valid @RequestBody InviteRequest request) {
        return inviteService.invite(request);
    }

    @GetMapping("/lecturers")
    public List<LecturerSummary> listLecturers() {
        var lecturers = userRepository.findByRole(UserRole.LECTURER);

        var allLecturerIds = lecturers.stream().map(u -> u.getId()).toList();
        var assignmentsByLecturerId = assignmentRepository.findByLecturerIdIn(allLecturerIds)
                .stream()
                .collect(Collectors.toMap(
                        a -> a.getLecturer().getId(),
                        a -> a,
                        (first, second) -> first
                ));

        return lecturers.stream()
                .map(lecturer -> {
                    LecturerCourseAssignment assignment = assignmentsByLecturerId.get(lecturer.getId());
                    return new LecturerSummary(
                            lecturer.getId(),
                            lecturer.getName(),
                            lecturer.getEmail(),
                            lecturer.getStatus().name(),
                            assignment != null ? assignment.getCourse().getName() : null,
                            assignment != null ? assignment.getCourse().getCourseCode() : null
                    );
                })
                .toList();
    }

    // ── Courses ────────────────────────────────────────────────────────────────

    @GetMapping("/courses")
    public List<CourseSummary> listCourses() {
        List<Course> courses = courseRepository.findAll();
        if (courses.isEmpty()) return List.of();

        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, Integer> countByCourse = studentRepository.countByCourseIdIn(courseIds)
                .stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> ((Long) row[1]).intValue()));

        return courses.stream()
                .map(c -> new CourseSummary(
                        c.getId(), c.getName(), c.getCourseCode(),
                        countByCourse.getOrDefault(c.getId(), 0)))
                .toList();
    }

    @PostMapping("/courses")
    @ResponseStatus(HttpStatus.CREATED)
    public CourseSummary createCourse(@Valid @RequestBody CreateCourseRequest request) {
        if (courseRepository.existsByCourseCode(request.courseCode())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A course with that code already exists.");
        }
        Course saved = courseRepository.save(
                Course.builder()
                        .name(request.name())
                        .courseCode(request.courseCode().toUpperCase())
                        .build());
        return new CourseSummary(saved.getId(), saved.getName(), saved.getCourseCode(), 0);
    }

    // ── Students ───────────────────────────────────────────────────────────────

    @GetMapping("/students")
    public List<StudentDetailDto> listStudents() {
        return adminStudentService.listAllStudents();
    }

    @PostMapping("/students/{studentId}/photo")
    public StudentDetailDto updateStudentPhoto(
            @PathVariable Long studentId,
            @RequestParam("photo") MultipartFile photo) {
        try {
            return adminStudentService.updatePhoto(studentId, photo.getBytes());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded photo.");
        }
    }

    /**
     * Registers a new student and computes their face embedding from the uploaded photo.
     *
     * <p>Accepts a multipart form with:
     * <ul>
     *   <li>{@code name}     - full name</li>
     *   <li>{@code email}    - student email (optional)</li>
     *   <li>{@code courseId} - Long ID of the course to enrol the student in</li>
     *   <li>{@code photo}    - JPEG or PNG reference photo for face recognition</li>
     * </ul>
     * <p>The student number (e.g. {@code B00000021}) is auto-assigned from the DB primary key.
     */
    @PostMapping("/students")
    @ResponseStatus(HttpStatus.CREATED)
    public StudentDetailDto registerStudent(
            @RequestParam("name")                                              String name,
            @RequestParam(value = "email", required = false, defaultValue = "") String email,
            @RequestParam("courseId")                                          Long courseId,
            @RequestParam("photo")                                             MultipartFile photo) {
        try {
            return adminStudentService.registerStudent(
                    name.trim(), email.trim(), courseId, photo.getBytes());
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded photo.");
        }
    }
}
