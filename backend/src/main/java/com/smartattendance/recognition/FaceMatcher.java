package com.smartattendance.recognition;

import java.util.List;

/**
 * Strategy interface for face matching algorithms.
 *
 * <p>Implementations compare a probe embedding against a list of candidate embeddings
 * and return the best match result. Using an interface here means the matching
 * algorithm can be swapped (e.g., Euclidean distance, ArcFace scoring) without
 * touching {@link FaceRecognitionService}.
 */
public interface FaceMatcher {

    /**
     * Finds the best match for the probe embedding among the given candidates.
     *
     * @param probe      the embedding extracted from the captured image
     * @param candidates all enrolled students' embeddings for the relevant course
     * @return a {@link MatchResult} with the best match above threshold, or noMatch()
     */
    MatchResult match(float[] probe, List<StudentEmbedding> candidates);
}
