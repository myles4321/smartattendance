package com.smartattendance.repository;

import com.smartattendance.model.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import org.springframework.data.jpa.repository.Modifying;

import java.util.List;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    List<AttendanceRecord> findBySessionId(Long sessionId);

    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);

    long countBySessionId(Long sessionId);

    // Returns [sessionId, count] pairs for all given sessions - avoids N+1 in session list
    @Query("SELECT r.session.id, COUNT(r) FROM AttendanceRecord r WHERE r.session.id IN :sessionIds GROUP BY r.session.id")
    List<Object[]> countBySessionIdIn(@Param("sessionIds") List<Long> sessionIds);

    // Eagerly fetches student so callers can read name/studentId without an open session
    @Query("SELECT r FROM AttendanceRecord r JOIN FETCH r.student WHERE r.session.id = :sessionId")
    List<AttendanceRecord> findBySessionIdWithStudent(@Param("sessionId") Long sessionId);

    // JPQL DELETE avoids the JPA select-then-delete behaviour of derived delete methods
    @Modifying
    @Query("DELETE FROM AttendanceRecord r WHERE r.session.id = :sessionId AND r.student.id = :studentId")
    void deleteBySessionIdAndStudentId(
            @Param("sessionId") Long sessionId,
            @Param("studentId") Long studentId);

    // Returns [studentId, count] pairs - counts how many sessions each student attended in a course
    @Query("SELECT r.student.id, COUNT(r) FROM AttendanceRecord r WHERE r.session.course.id = :courseId GROUP BY r.student.id")
    List<Object[]> countAttendancePerStudentForCourse(@Param("courseId") Long courseId);
}
