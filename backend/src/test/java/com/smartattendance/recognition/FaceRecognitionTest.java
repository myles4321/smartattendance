package com.smartattendance.recognition;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.model.FaceProfile;
import com.smartattendance.model.Student;
import com.smartattendance.repository.FaceProfileRepository;
import org.bytedeco.opencv.opencv_core.Mat;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the face recognition module.
 *
 * All tests use mocks so no OpenCV model files are required on disk.
 * OpenCV native libraries are still loaded (opencv-platform is on the classpath),
 * which allows us to create real Mat objects for the pipeline tests.
 */
@ExtendWith(MockitoExtension.class)
class FaceRecognitionTest {

    @Mock private FaceDetector detector;
    @Mock private FaceEmbeddingExtractor extractor;
    @Mock private FaceProfileRepository faceProfileRepository;

    private CosineSimilarityMatcher matcher;
    private FaceRecognitionService service;

    @BeforeEach
    void setUp() {
        matcher = new CosineSimilarityMatcher(0.6f);
        service = new FaceRecognitionService(detector, extractor, matcher, faceProfileRepository, new ObjectMapper());
    }

    // ── CosineSimilarityMatcher — pure math, no mocks needed ─────────────────

    @Test
    void matcher_identicalEmbeddings_returnsPerfectMatch() {
        float[] embedding = {1.0f, 0.0f, 0.0f};
        List<StudentEmbedding> candidates = List.of(new StudentEmbedding(42L, new float[]{1.0f, 0.0f, 0.0f}));

        MatchResult result = matcher.match(embedding, candidates);

        assertThat(result.matched()).isTrue();
        assertThat(result.faceDetected()).isTrue();
        assertThat(result.studentId()).isEqualTo(42L);
        assertThat(result.confidence()).isCloseTo(1.0f, org.assertj.core.data.Offset.offset(0.001f));
    }

    @Test
    void matcher_orthogonalEmbeddings_returnsNoMatch() {
        // [1,0,0] and [0,1,0] are orthogonal — cosine similarity = 0.0, below any reasonable threshold
        float[] probe = {1.0f, 0.0f, 0.0f};
        List<StudentEmbedding> candidates = List.of(new StudentEmbedding(7L, new float[]{0.0f, 1.0f, 0.0f}));

        MatchResult result = matcher.match(probe, candidates);

        // noMatch() means a face embedding was processed but no candidate exceeded the threshold.
        // faceDetected = true because we reached the matching stage with a valid embedding.
        assertThat(result.matched()).isFalse();
        assertThat(result.faceDetected()).isTrue();
        assertThat(result.studentId()).isNull();
    }

    // ── FaceRecognitionService pipeline tests ─────────────────────────────────

    @Test
    void identifyFromDecoded_noFaceDetected_returnsNoFace() {
        when(detector.detect(any())).thenReturn(null);

        MatchResult result = service.identifyFromDecoded(new Mat(), 1L);

        assertThat(result.matched()).isFalse();
        assertThat(result.faceDetected()).isFalse();
        assertThat(result.studentId()).isNull();
    }

    @Test
    void identifyFromDecoded_noMatchingProfile_returnsNoMatch() {
        when(detector.detect(any())).thenReturn(new FaceDetector.DetectionResult(new Mat(), new Mat()));
        when(extractor.extractEmbedding(any(), any())).thenReturn(new float[]{1.0f, 0.0f, 0.0f});
        when(faceProfileRepository.findByCourseIdWithEmbedding(eq(1L))).thenReturn(List.of());

        MatchResult result = service.identifyFromDecoded(new Mat(), 1L);

        assertThat(result.matched()).isFalse();
        assertThat(result.studentId()).isNull();
    }

    @Test
    void identifyFromDecoded_matchingProfile_returnsMatchedResult() throws Exception {
        // Probe embedding: [1, 0, 0]
        when(detector.detect(any())).thenReturn(new FaceDetector.DetectionResult(new Mat(), new Mat()));
        when(extractor.extractEmbedding(any(), any())).thenReturn(new float[]{1.0f, 0.0f, 0.0f});

        // Candidate with identical embedding stored as JSON
        Student student = new Student();
        student.setId(99L);
        FaceProfile profile = new FaceProfile();
        profile.setStudent(student);
        profile.setEmbeddingJson("[1.0, 0.0, 0.0]");

        when(faceProfileRepository.findByCourseIdWithEmbedding(eq(1L))).thenReturn(List.of(profile));

        MatchResult result = service.identifyFromDecoded(new Mat(), 1L);

        assertThat(result.matched()).isTrue();
        assertThat(result.faceDetected()).isTrue();
        assertThat(result.studentId()).isEqualTo(99L);
        assertThat(result.confidence()).isGreaterThan(0.6f);
    }
}
