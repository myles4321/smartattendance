package com.smartattendance.repository;

import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.enums.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceSessionRepository extends JpaRepository<AttendanceSession, Long> {

    Optional<AttendanceSession> findByQrToken(String qrToken);

    List<AttendanceSession> findByCourseIdOrderByClassDateDesc(Long courseId);

    // Duplicate-session guard — used before creating a new session for this course+date
    @Query("SELECT s FROM AttendanceSession s WHERE s.course.id = :courseId AND s.classDate = :classDate AND s.status = :status")
    Optional<AttendanceSession> findByCourseIdAndClassDateAndStatus(
            @Param("courseId") Long courseId,
            @Param("classDate") LocalDate classDate,
            @Param("status") SessionStatus status);

    // Ownership-aware lookup — eagerly fetches course so controllers can read name/code
    @Query("SELECT s FROM AttendanceSession s JOIN FETCH s.course WHERE s.id = :id AND s.createdBy.id = :lecturerId")
    Optional<AttendanceSession> findByIdAndCreatedByIdWithCourse(
            @Param("id") Long id,
            @Param("lecturerId") Long lecturerId);
}
