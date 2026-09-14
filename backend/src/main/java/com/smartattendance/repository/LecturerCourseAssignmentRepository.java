package com.smartattendance.repository;

import com.smartattendance.model.LecturerCourseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LecturerCourseAssignmentRepository extends JpaRepository<LecturerCourseAssignment, Long> {

    List<LecturerCourseAssignment> findByLecturerId(Long lecturerId);

    Optional<LecturerCourseAssignment> findByLecturerIdAndCourseId(Long lecturerId, Long courseId);
}
