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

    // Returns only the student IDs that have a face profile WITH a computed embedding.
    // A profile row with null embeddingJson means detection failed — the student won't
    // be matched at check-in, so showing them as "Enrolled" would be misleading.
    @Query("""
            SELECT fp.student.id FROM FaceProfile fp
            WHERE fp.student.id IN :studentIds
              AND fp.embeddingJson IS NOT NULL
              AND fp.embeddingJson <> ''
            """)
    Set<Long> findStudentIdsWithProfileIn(@Param("studentIds") List<Long> studentIds);

    // Eagerly fetches student for all profiles — used by DataSeeder to avoid LazyInitializationException
    @Query("SELECT fp FROM FaceProfile fp JOIN FETCH fp.student")
    List<FaceProfile> findAllWithStudent();

    // Loads all profiles with computed embeddings for students in a given course.
    // JOIN FETCH ensures student.id is accessible outside a transaction (open-in-view=false).
    @Query("""
            SELECT fp FROM FaceProfile fp
            JOIN FETCH fp.student s
            WHERE s.course.id = :courseId
              AND fp.embeddingJson IS NOT NULL
              AND fp.embeddingJson <> ''
            """)
    List<FaceProfile> findByCourseIdWithEmbedding(@Param("courseId") Long courseId);
}
