package com.smartattendance.controller;

import com.smartattendance.dto.CourseSummary;
import com.smartattendance.model.User;
import com.smartattendance.repository.LecturerCourseAssignmentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/lecturer")
@RequiredArgsConstructor
public class LecturerController {

    private final LecturerCourseAssignmentRepository assignmentRepository;

    @GetMapping("/courses")
    public List<CourseSummary> getMyCourses(@AuthenticationPrincipal User lecturer) {
        return assignmentRepository.findByLecturerId(lecturer.getId()).stream()
                .map(a -> new CourseSummary(
                        a.getCourse().getId(),
                        a.getCourse().getName(),
                        a.getCourse().getCourseCode()))
                .toList();
    }
}
