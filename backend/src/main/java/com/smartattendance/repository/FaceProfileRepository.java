package com.smartattendance.repository;

import com.smartattendance.model.FaceProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FaceProfileRepository extends JpaRepository<FaceProfile, Long> {

    // Finds the face profile for a given student by the student's primary key (Long id)
    Optional<FaceProfile> findByStudentId(Long studentId);
}
