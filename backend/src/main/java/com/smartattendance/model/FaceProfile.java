package com.smartattendance.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "face_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FaceProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "student_id", nullable = false, unique = true)
    private Student student;

    // Serialised float[] embedding from the face recognition model.
    // Stored as TEXT because a 512-element float array serialises to ~4KB of JSON.
    // Populated by DataSeeder in Phase 6 once model files are available.
    @Column(columnDefinition = "TEXT")
    private String embeddingJson;

    // Filesystem path to the reference photo relative to the project root.
    // e.g. "models/faces/B00100001.jpg"
    @Column
    private String referenceImagePath;
}
