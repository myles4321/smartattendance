package com.smartattendance.dto;

/**
 * Response body for {@code GET /api/checkin/{token}/verify}.
 *
 * <ul>
 *   <li>{@code valid=true} — session is open and not expired; {@code courseName} and
 *       {@code sessionId} are populated.</li>
 *   <li>{@code valid=false, reason="NOT_FOUND"} — no session exists for this token.</li>
 *   <li>{@code valid=false, reason="EXPIRED"} — session is closed or past its expiry time.</li>
 * </ul>
 */
public record VerifyResponse(
        boolean valid,
        String reason,
        String courseName,
        Long sessionId
) {}
