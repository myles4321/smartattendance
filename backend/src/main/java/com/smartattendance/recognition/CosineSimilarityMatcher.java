package com.smartattendance.recognition;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Matches a probe embedding against candidates using cosine similarity.
 *
 * <p>Cosine similarity = dot(a, b) / (|a| * |b|). A result of 1.0 means identical
 * vectors; 0.0 means orthogonal. The matching threshold is read from
 * {@code face.similarity.threshold} in {@code application.properties}.
 */
@Service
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
            if (similarity > bestSimilarity) {
                bestSimilarity = similarity;
                bestStudentId = candidate.studentId();
            }
        }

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
