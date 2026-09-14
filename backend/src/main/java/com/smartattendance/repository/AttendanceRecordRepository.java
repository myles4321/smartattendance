package com.smartattendance.repository;

import com.smartattendance.model.AttendanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AttendanceRecordRepository extends JpaRepository<AttendanceRecord, Long> {

    List<AttendanceRecord> findBySessionId(Long sessionId);

    boolean existsBySessionIdAndStudentId(Long sessionId, Long studentId);
}
