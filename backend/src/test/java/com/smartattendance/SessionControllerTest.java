package com.smartattendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.model.Course;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Fresh context so session rows created here don't affect other test classes
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class SessionControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired AttendanceSessionRepository sessionRepository;
    @Autowired JwtService jwtService;

    // ── POST /api/lecturer/courses/{courseId}/sessions ────────────────────────

    @Test
    void createSession_withAssignedLecturer_returns201() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("classDate", LocalDate.now().toString()));

        mockMvc.perform(post("/api/lecturer/courses/" + sarahCourseId() + "/sessions")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.qrToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresAt").isNotEmpty())
                .andExpect(jsonPath("$.courseName").isNotEmpty())
                .andExpect(jsonPath("$.courseCode").isNotEmpty());
    }

    @Test
    void createSession_duplicate_returns409() throws Exception {
        // Create the first session
        String body = objectMapper.writeValueAsString(Map.of("classDate", LocalDate.now().plusDays(1).toString()));
        mockMvc.perform(post("/api/lecturer/courses/" + sarahCourseId() + "/sessions")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        // Attempt to create a second session for the same course+date → 409
        mockMvc.perform(post("/api/lecturer/courses/" + sarahCourseId() + "/sessions")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void createSession_withUnassignedLecturer_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("classDate", LocalDate.now().plusDays(2).toString()));

        // James tries to start a session in Sarah's course
        mockMvc.perform(post("/api/lecturer/courses/" + sarahCourseId() + "/sessions")
                        .header("Authorization", "Bearer " + jamesToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    // ── GET /api/lecturer/sessions/{sessionId}/qr ─────────────────────────────

    @Test
    void getQrCode_withOwningLecturer_returnsPng() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(3));

        mockMvc.perform(get("/api/lecturer/sessions/" + sessionId + "/qr")
                        .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
    }

    @Test
    void getQrCode_withWrongLecturer_returns403() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(4));

        mockMvc.perform(get("/api/lecturer/sessions/" + sessionId + "/qr")
                        .header("Authorization", "Bearer " + jamesToken()))
                .andExpect(status().isForbidden());
    }

    // ── POST /api/lecturer/sessions/{sessionId}/close ─────────────────────────

    @Test
    void closeSession_withOwningLecturer_returnsClosedStatus() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(5));

        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/close")
                        .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private String sarahToken() {
        return userRepository.findByEmail("sarah.mitchell@stfx.ca")
                .map(jwtService::generateToken)
                .orElseThrow();
    }

    private String jamesToken() {
        return userRepository.findByEmail("james.okafor@stfx.ca")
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

    /** Creates a session for Sarah's course on the given date and returns its ID. */
    private Long createSarahSession(LocalDate date) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("classDate", date.toString()));
        String response = mockMvc.perform(post("/api/lecturer/courses/" + sarahCourseId() + "/sessions")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }
}
