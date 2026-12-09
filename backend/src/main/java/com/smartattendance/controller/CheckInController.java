package com.smartattendance.controller;

import com.smartattendance.dto.CheckInResponse;
import com.smartattendance.dto.VerifyResponse;
import com.smartattendance.service.CheckInService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Public endpoints for the student check-in flow.
 *
 * <p>No authentication required - these routes are permitted in {@code SecurityConfig}
 * via {@code .requestMatchers("/api/checkin/**").permitAll()}.
 *
 * <p>Endpoints:
 * <ul>
 *   <li>{@code GET  /api/checkin/{token}/verify} - validate QR token before showing camera</li>
 *   <li>{@code POST /api/checkin/{token}}        - submit face photo for recognition</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/checkin")
@RequiredArgsConstructor
public class CheckInController {

    private final CheckInService checkInService;

    @GetMapping("/{token}/verify")
    public VerifyResponse verify(@PathVariable String token) {
        return checkInService.verifyToken(token);
    }

    @PostMapping("/{token}")
    public CheckInResponse checkIn(
            @PathVariable String token,
            @RequestParam("image") MultipartFile image) {
        try {
            return checkInService.checkIn(token, image.getBytes());
        } catch (IOException e) {
            return new CheckInResponse(false, "UPLOAD_ERROR", null, false);
        }
    }
}
