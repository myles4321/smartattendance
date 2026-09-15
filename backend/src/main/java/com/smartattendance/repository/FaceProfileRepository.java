package com.smartattendance.repository;

import com.smartattendance.model.FaceProfile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface FaceProfileRepository extends JpaRepository<FaceProfile, Long> {

    // Finds the face profile for a given student by the student's primary key (Long id)
    Optional<FaceProfile> findByStudentId(Long studentId);

    boolean existsByStudentId(Long studentId);

    // Returns only the student IDs that have a face profile — avoids N+1 in the student list
    @Query("SELECT fp.student.id FROM FaceProfile fp WHERE fp.student.id IN :studentIds")
    Set<Long> findStudentIdsWithProfileIn(@Param("studentIds") List<Long> studentIds);
}
