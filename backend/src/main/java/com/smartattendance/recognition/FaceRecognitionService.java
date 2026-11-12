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

@Service
@RequiredArgsConstructor
@Slf4j
public class FaceRecognitionService {

    private final FaceDetector detector;
    private final FaceEmbeddingExtractor extractor;
    private final FaceMatcher matcher;
    private final FaceProfileRepository faceProfileRepository;
    private final ObjectMapper objectMapper;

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

    MatchResult identifyFromDecoded(Mat image, Long courseId) {
        FaceDetector.DetectionResult detection = detector.detect(image);

        if (detection == null) {
            log.info("FaceRecognitionService: no face detected in live capture — returning noFace.");
            return MatchResult.noFace();
        }

        try {
            float[] embedding = extractor.extractEmbedding(detection.processedImage(), detection.faceRow());
            List<StudentEmbedding> candidates = loadCandidates(courseId);
            return matcher.match(embedding, candidates);
        } finally {
            detection.processedImage().release();
            detection.faceRow().release();
        }
    }

    private Mat decodeImageBytes(byte[] imageBytes) {
        BytePointer ptr = new BytePointer(imageBytes);
        Mat rawData = new Mat(1, imageBytes.length, CV_8UC1, ptr);
        Mat decoded = imdecode(rawData, IMREAD_COLOR);
        rawData.release();
        return decoded;
    }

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
