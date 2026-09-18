package com.smartattendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Course;
import com.smartattendance.model.enums.SessionStatus;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Fresh context to avoid session-count collisions with other test classes
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CheckInControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired AttendanceSessionRepository sessionRepository;
    @Autowired JwtService jwtService;

    // ── GET /api/checkin/{token}/verify ────────────────────────────────────────

    @Test
    void verify_withValidToken_returnsValidResponse() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(20));
        String token = getQrToken(sessionId);

        mockMvc.perform(get("/api/checkin/" + token + "/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(true))
                .andExpect(jsonPath("$.reason").doesNotExist())
                .andExpect(jsonPath("$.courseName").value("Software Engineering"))
                .andExpect(jsonPath("$.sessionId").value(sessionId));
    }

    @Test
    void verify_withUnknownToken_returnsNotFound() throws Exception {
        mockMvc.perform(get("/api/checkin/this-token-does-not-exist/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.reason").value("NOT_FOUND"));
    }

    @Test
    void verify_withClosedSession_returnsExpired() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(21));
        // Close it via the lecturer API
        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/close")
                        .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk());

        String token = getQrToken(sessionId);
        mockMvc.perform(get("/api/checkin/" + token + "/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.reason").value("EXPIRED"));
    }

    @Test
    void verify_withPastExpirySession_returnsExpired() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(22));
        // Wind the expiry back to the past directly in the DB
        AttendanceSession session = sessionRepository.findById(sessionId).orElseThrow();
        session.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        sessionRepository.save(session);

        String token = getQrToken(sessionId);
        mockMvc.perform(get("/api/checkin/" + token + "/verify"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valid").value(false))
                .andExpect(jsonPath("$.reason").value("EXPIRED"));
    }

    // ── POST /api/checkin/{token} ──────────────────────────────────────────────

    @Test
    void checkIn_withInvalidToken_returnsNotFound() throws Exception {
        MockMultipartFile image = new MockMultipartFile(
                "image", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/checkin/nonexistent-token").file(image))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.reason").value("NOT_FOUND"));
    }

    @Test
    void checkIn_withValidToken_noModelFiles_returnsNoFaceDetected() throws Exception {
        // Face recognition models are not present in the test environment.
        // FaceRecognitionService.identifyStudent() returns MatchResult.noFace(),
        // so the endpoint should report NO_FACE_DETECTED.
        Long sessionId = createSarahSession(LocalDate.now().plusDays(23));
        String token = getQrToken(sessionId);

        MockMultipartFile image = new MockMultipartFile(
                "image", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/checkin/" + token).file(image))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.reason").value("NO_FACE_DETECTED"));
    }

    @Test
    void checkIn_withExpiredSession_returnsExpired() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(24));
        // Wind expiry back
        AttendanceSession session = sessionRepository.findById(sessionId).orElseThrow();
        session.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        sessionRepository.save(session);

        String token = getQrToken(sessionId);
        MockMultipartFile image = new MockMultipartFile(
                "image", "photo.jpg", MediaType.IMAGE_JPEG_VALUE, new byte[]{1, 2, 3});

        mockMvc.perform(multipart("/api/checkin/" + token).file(image))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.reason").value("EXPIRED"));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String sarahToken() {
        return userRepository.findByEmail("sarah.mitchell@stfx.ca")
                .map(jwtService::generateToken)
                .orElseThrow();
    }

    private Long sarahCourseId() {
        return courseRepository.findAll().stream()
                .filter(c -> c.getCourseCode().equals("CSCI-401"))
                .map(Course::getId)
                .findFirst()
                .orElseThrow();
    }

    /** Creates an OPEN session for Sarah's course on the given date. Returns the session ID. */
    private Long createSarahSession(LocalDate date) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("classDate", date.toString()));
        String response = mockMvc.perform(
                        post("/api/lecturer/courses/" + sarahCourseId() + "/sessions")
                                .header("Authorization", "Bearer " + sarahToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    /** Fetches the QR token for the given session directly from the repository. */
    private String getQrToken(Long sessionId) {
        return sessionRepository.findById(sessionId)
                .map(AttendanceSession::getQrToken)
                .orElseThrow();
    }
}
