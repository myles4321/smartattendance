package com.smartattendance.repository;

import com.smartattendance.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StudentRepository extends JpaRepository<Student, Long> {

    List<Student> findByCourseId(Long courseId);

    long countByCourseId(Long courseId);
}
