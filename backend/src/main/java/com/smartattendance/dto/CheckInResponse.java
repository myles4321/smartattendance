package com.smartattendance.dto;

/**
 * Response body for {@code POST /api/checkin/{token}}.
 *
 * <p>All outcomes use HTTP 200 so the frontend can uniformly read the response body:
 * <ul>
 *   <li>{@code success=true, alreadyRecorded=false} — check-in saved.</li>
 *   <li>{@code success=true, alreadyRecorded=true} — student was already recorded this session.</li>
 *   <li>{@code success=false, reason="NO_FACE_DETECTED"} — no face found in the image.</li>
 *   <li>{@code success=false, reason="NO_MATCH"} — face found but not in the enrolled roster.</li>
 *   <li>{@code success=false, reason="NOT_FOUND"} — token does not exist.</li>
 *   <li>{@code success=false, reason="EXPIRED"} — session is closed or past expiry.</li>
 * </ul>
 */
public record CheckInResponse(
        boolean success,
        String reason,
        String studentName,
        boolean alreadyRecorded
) {}
