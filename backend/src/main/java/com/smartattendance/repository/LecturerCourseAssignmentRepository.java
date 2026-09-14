package com.smartattendance.repository;

import com.smartattendance.model.LecturerCourseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LecturerCourseAssignmentRepository extends JpaRepository<LecturerCourseAssignment, Long> {

    // Eagerly fetches the course so callers can read course fields without an open session
    @Query("SELECT a FROM LecturerCourseAssignment a JOIN FETCH a.course WHERE a.lecturer.id = :lecturerId")
    List<LecturerCourseAssignment> findByLecturerId(@Param("lecturerId") Long lecturerId);

    // Batch lookup for all lecturers — avoids N+1 in the lecturer list view
    @Query("SELECT a FROM LecturerCourseAssignment a JOIN FETCH a.course WHERE a.lecturer.id IN :lecturerIds")
    List<LecturerCourseAssignment> findByLecturerIdIn(@Param("lecturerIds") List<Long> lecturerIds);

    Optional<LecturerCourseAssignment> findByLecturerIdAndCourseId(Long lecturerId, Long courseId);
}
