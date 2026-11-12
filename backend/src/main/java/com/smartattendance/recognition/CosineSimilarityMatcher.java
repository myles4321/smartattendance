package com.smartattendance.recognition;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class CosineSimilarityMatcher implements FaceMatcher {

    private final float threshold;

    public CosineSimilarityMatcher(@Value("${face.similarity.threshold}") float threshold) {
        this.threshold = threshold;
    }

    @Override
    public MatchResult match(float[] probe, List<StudentEmbedding> candidates) {
        if (candidates.isEmpty()) {
            return MatchResult.noMatch();
        }

        Long bestStudentId = null;
        float bestSimilarity = -1f;

        for (StudentEmbedding candidate : candidates) {
            float similarity = cosineSimilarity(probe, candidate.embedding());
            log.info("FaceMatcher: student={} similarity={}", candidate.studentId(), String.format("%.4f", similarity));
            if (similarity > bestSimilarity) {
                bestSimilarity = similarity;
                bestStudentId = candidate.studentId();
            }
        }

        log.info("FaceMatcher: best similarity={} (threshold={}) → student {}",
                String.format("%.4f", bestSimilarity), threshold, bestStudentId);

        if (bestSimilarity >= threshold) {
            return new MatchResult(true, true, bestStudentId, bestSimilarity);
        }
        return MatchResult.noMatch();
    }

    private float cosineSimilarity(float[] a, float[] b) {
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;

        int length = Math.min(a.length, b.length);
        for (int i = 0; i < length; i++) {
            dot   += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }

        double denominator = Math.sqrt(normA) * Math.sqrt(normB);
        if (denominator == 0.0) {
            return 0f;
        }
        return (float)(dot / denominator);
    }
}
