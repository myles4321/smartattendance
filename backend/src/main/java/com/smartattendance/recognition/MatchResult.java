package com.smartattendance.recognition;

/**
 * The outcome of a face recognition attempt against the enrolled student roster.
 *
 * @param matched       true if a student was identified above the similarity threshold
 * @param faceDetected  true if a face was found in the image (may still be unmatched)
 * @param studentId     the matched student's database ID, or null if not matched
 * @param confidence    cosine similarity score of the best match (0 if unmatched)
 */
public record MatchResult(boolean matched, boolean faceDetected, Long studentId, float confidence) {

    /** No face was detected in the image — camera angle, lighting, or obstruction. */
    public static MatchResult noFace() {
        return new MatchResult(false, false, null, 0f);
    }

    /** A face was detected but did not match any enrolled student above threshold. */
    public static MatchResult noMatch() {
        return new MatchResult(false, true, null, 0f);
    }
}
