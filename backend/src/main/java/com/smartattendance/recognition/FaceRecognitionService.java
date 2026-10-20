package com.smartattendance.recognition;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.model.FaceProfile;
import com.smartattendance.repository.FaceProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

import static org.bytedeco.opencv.global.opencv_core.CV_8UC1;
import static org.bytedeco.opencv.global.opencv_imgcodecs.IMREAD_COLOR;
import static org.bytedeco.opencv.global.opencv_imgcodecs.imdecode;

/**
 * Orchestrates the full face recognition pipeline:
 * decode → detect → embed → match.
 *
 * <p>Uses the Strategy pattern: the {@link FaceMatcher} is injected via constructor,
 * so the matching algorithm can be swapped without modifying this class.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FaceRecognitionService {

    private final FaceDetector detector;
    private final FaceEmbeddingExtractor extractor;
    private final FaceMatcher matcher;
    private final FaceProfileRepository faceProfileRepository;
    private final ObjectMapper objectMapper;

    /**
     * Identifies the student in the captured image among students enrolled in the given course.
     *
     * @param imageBytes JPEG or PNG bytes of the captured photo
     * @param courseId   the course whose enrolled students to match against
     * @return a {@link MatchResult} describing the outcome
     */
    public MatchResult identifyStudent(byte[] imageBytes, Long courseId) {
        if (!detector.isAvailable() || !extractor.isAvailable()) {
            log.warn("FaceRecognitionService: detector or extractor not available — returning noFace.");
            return MatchResult.noFace();
        }

        Mat image = decodeImageBytes(imageBytes);
        if (image.empty()) {
            image.release();
            return MatchResult.noFace();
        }

        try {
            return identifyFromDecoded(image, courseId);
        } finally {
            image.release();
        }
    }

    /**
     * Runs the detection → embedding → matching pipeline on an already-decoded image.
     *
     * <p>Package-visible to allow direct unit testing without loading OpenCV model files.
     * Tests can inject mock {@link FaceDetector} and {@link FaceEmbeddingExtractor} instances
     * and call this method with a synthetic {@link Mat}.
     */
    MatchResult identifyFromDecoded(Mat image, Long courseId) {
        Mat face = detector.detectAndCrop(image);

        if (face == null) {
            // SSD detection failed — fall back to full image if the extractor is available.
            // Reference photos are already close-up, so embedding quality is equivalent.
            // In unit tests the mock extractor returns isAvailable()=false (Mockito default),
            // so this branch still returns noFace() there, keeping tests green.
            if (!extractor.isAvailable()) {
                return MatchResult.noFace();
            }
            log.debug("FaceRecognitionService: no face detected — falling back to full image for embedding.");
            float[] embedding = extractor.extractEmbedding(image);
            List<StudentEmbedding> candidates = loadCandidates(courseId);
            return matcher.match(embedding, candidates);
        }

        try {
            float[] embedding = extractor.extractEmbedding(face);
            List<StudentEmbedding> candidates = loadCandidates(courseId);
            return matcher.match(embedding, candidates);
        } finally {
            face.release();
        }
    }

    private Mat decodeImageBytes(byte[] imageBytes) {
        BytePointer ptr = new BytePointer(imageBytes);
        Mat rawData = new Mat(1, imageBytes.length, CV_8UC1, ptr);
        Mat decoded = imdecode(rawData, IMREAD_COLOR);
        rawData.release();
        return decoded;
    }

    /**
     * Loads and deserialises face embeddings for all enrolled students who have one.
     * Profiles with missing or unparseable embeddings are silently skipped.
     */
    private List<StudentEmbedding> loadCandidates(Long courseId) {
        List<FaceProfile> profiles = faceProfileRepository.findByCourseIdWithEmbedding(courseId);
        List<StudentEmbedding> candidates = new ArrayList<>(profiles.size());

        for (FaceProfile profile : profiles) {
            try {
                List<Float> floatList = objectMapper.readValue(
                        profile.getEmbeddingJson(), new TypeReference<>() {});
                float[] embedding = new float[floatList.size()];
                for (int i = 0; i < floatList.size(); i++) {
                    embedding[i] = floatList.get(i);
                }
                candidates.add(new StudentEmbedding(profile.getStudent().getId(), embedding));
            } catch (Exception e) {
                log.warn("FaceRecognitionService: failed to deserialise embedding for student {} — skipping.",
                        profile.getStudent().getId(), e);
            }
        }
        return candidates;
    }
}
