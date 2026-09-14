package com.smartattendance.controller;

import com.smartattendance.dto.CourseSummary;
import com.smartattendance.dto.InviteRequest;
import com.smartattendance.dto.InviteResponse;
import com.smartattendance.dto.LecturerSummary;
import com.smartattendance.model.LecturerCourseAssignment;
import com.smartattendance.model.enums.UserRole;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.LecturerCourseAssignmentRepository;
import com.smartattendance.repository.StudentRepository;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.service.InviteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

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

    @GetMapping("/dashboard")
    public Map<String, Long> dashboard() {
        return Map.of(
                "lecturerCount", userRepository.countByRole(UserRole.LECTURER),
                "courseCount", courseRepository.count(),
                "studentCount", studentRepository.count()
        );
    }

    @PostMapping("/lecturers/invite")
    public InviteResponse inviteLecturer(@Valid @RequestBody InviteRequest request) {
        return inviteService.invite(request);
    }

    @GetMapping("/lecturers")
    public List<LecturerSummary> listLecturers() {
        var lecturers = userRepository.findByRole(UserRole.LECTURER);

        // Fetch all assignments in one query and index by lecturerId to avoid N+1
        var allLecturerIds = lecturers.stream().map(u -> u.getId()).toList();
        var assignmentsByLecturerId = assignmentRepository.findByLecturerIdIn(allLecturerIds)
                .stream()
                .collect(Collectors.toMap(
                        a -> a.getLecturer().getId(),
                        a -> a,
                        (first, second) -> first   // keep the first if somehow duplicated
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

    @GetMapping("/courses")
    public List<CourseSummary> listCourses() {
        return courseRepository.findAll().stream()
                .map(c -> new CourseSummary(c.getId(), c.getName(), c.getCourseCode()))
                .toList();
    }
}
