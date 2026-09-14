package com.smartattendance.controller;

import com.smartattendance.model.enums.UserRole;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.StudentRepository;
import com.smartattendance.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final StudentRepository studentRepository;

    @GetMapping("/dashboard")
    public Map<String, Long> dashboard() {
        return Map.of(
                "lecturerCount", userRepository.countByRole(UserRole.LECTURER),
                "courseCount", courseRepository.count(),
                "studentCount", studentRepository.count()
        );
    }
}
