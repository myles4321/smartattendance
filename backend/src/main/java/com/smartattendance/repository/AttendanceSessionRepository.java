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

    // Public check-in lookup — eagerly fetches course so CheckInService can read name/id
    // without an open transaction (open-in-view=false)
    @Query("SELECT s FROM AttendanceSession s JOIN FETCH s.course WHERE s.qrToken = :token")
    Optional<AttendanceSession> findByQrTokenWithCourse(@Param("token") String token);

    long countByCourseId(Long courseId);
}
