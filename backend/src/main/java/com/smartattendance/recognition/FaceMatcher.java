package com.smartattendance.recognition;

import java.util.List;

public interface FaceMatcher {

    MatchResult match(float[] probe, List<StudentEmbedding> candidates);
}
