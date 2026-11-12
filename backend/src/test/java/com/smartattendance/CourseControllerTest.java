package com.smartattendance;

import com.smartattendance.model.Course;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Fresh context so user counts from InviteControllerTest don't interfere
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class CourseControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired JwtService jwtService;

    // ── GET /api/lecturer/courses/{courseId}/students ────────────────────────

    @Test
    void getStudents_withAssignedLecturer_returnsStudentList() throws Exception {
        Long sarahCourseId = sarahCourseId();

        mockMvc.perform(get("/api/lecturer/courses/" + sarahCourseId + "/students")
                .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$[0].name").isNotEmpty())
                .andExpect(jsonPath("$[0].studentId").isNotEmpty())
                // Seeded students have FaceProfile rows but embeddingJson is null — hasFaceProfile correctly returns false
                .andExpect(jsonPath("$[0].hasFaceProfile").value(false));
    }

    @Test
    void getStudents_withUnassignedLecturer_returns403() throws Exception {
        // James tries to access Sarah's course
        Long sarahCourseId = sarahCourseId();

        mockMvc.perform(get("/api/lecturer/courses/" + sarahCourseId + "/students")
                .header("Authorization", "Bearer " + jamesToken()))
                .andExpect(status().isForbidden());
    }

    @Test
    void getStudents_withoutToken_returns401() throws Exception {
        Long sarahCourseId = sarahCourseId();

        mockMvc.perform(get("/api/lecturer/courses/" + sarahCourseId + "/students"))
                .andExpect(status().isUnauthorized());
    }

    // ── GET /api/lecturer/courses/{courseId}/sessions ────────────────────────

    @Test
    void getSessions_withAssignedLecturer_returnsSeededSessions() throws Exception {
        Long sarahCourseId = sarahCourseId();

        mockMvc.perform(get("/api/lecturer/courses/" + sarahCourseId + "/sessions")
                .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void getSessions_withUnassignedLecturer_returns403() throws Exception {
        // James tries to access Sarah's course sessions
        Long sarahCourseId = sarahCourseId();

        mockMvc.perform(get("/api/lecturer/courses/" + sarahCourseId + "/sessions")
                .header("Authorization", "Bearer " + jamesToken()))
                .andExpect(status().isForbidden());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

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

    /** Returns the ID of the course assigned to Sarah (CSCI-401 Software Engineering). */
    private Long sarahCourseId() {
        return courseRepository.findAll().stream()
                .filter(c -> c.getCourseCode().equals("CSCI-401"))
                .map(Course::getId)
                .findFirst()
                .orElseThrow();
    }
}
