package com.smartattendance.repository;

import com.smartattendance.model.Student;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface StudentRepository extends JpaRepository<Student, Long> {

    List<Student> findByCourseId(Long courseId);

    long countByCourseId(Long courseId);

    boolean existsByStudentId(String studentId);

    /** Fetches all students with their course in a single query to avoid N+1 on admin list. */
    @Query("SELECT s FROM Student s JOIN FETCH s.course ORDER BY s.id ASC")
    List<Student> findAllWithCourse();

    /** Returns [courseId, count] pairs for the given course IDs - avoids N+1 on course list. */
    @Query("SELECT s.course.id, COUNT(s) FROM Student s WHERE s.course.id IN :courseIds GROUP BY s.course.id")
    List<Object[]> countByCourseIdIn(@Param("courseIds") List<Long> courseIds);
}
