package com.smartattendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.dto.AcceptInviteRequest;
import com.smartattendance.dto.InviteRequest;
import com.smartattendance.model.User;
import com.smartattendance.model.enums.UserRole;
import com.smartattendance.model.enums.UserStatus;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class InviteControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired JwtService jwtService;

    // ── POST /api/admin/lecturers/invite ─────────────────────────────────────

    @Test
    void invite_withValidInput_createsUserAndReturnsInviteUrl() throws Exception {
        Long courseId = courseRepository.findAll().get(0).getId();
        var request = new InviteRequest("Dr. New Lecturer", "newlecturer@stfx.ca", courseId);

        mockMvc.perform(post("/api/admin/lecturers/invite")
                .header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inviteUrl").value(org.hamcrest.Matchers.containsString("/invite/")));

        // Verify the user was persisted in INVITED status
        var createdUser = userRepository.findByEmail("newlecturer@stfx.ca");
        assertThat(createdUser).isPresent();
        assertThat(createdUser.get().getStatus()).isEqualTo(UserStatus.INVITED);
        assertThat(createdUser.get().getRole()).isEqualTo(UserRole.LECTURER);
        assertThat(createdUser.get().getInviteToken()).isNotNull();
        assertThat(createdUser.get().getInviteExpiresAt()).isNotNull();
    }

    @Test
    void invite_withDuplicateEmail_returns409() throws Exception {
        Long courseId = courseRepository.findAll().get(0).getId();
        // sarah.mitchell@stfx.ca is already seeded
        var request = new InviteRequest("Duplicate", "sarah.mitchell@stfx.ca", courseId);

        mockMvc.perform(post("/api/admin/lecturers/invite")
                .header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict());
    }

    @Test
    void invite_withInvalidCourseId_returns404() throws Exception {
        var request = new InviteRequest("Ghost", "ghost@stfx.ca", 99999L);

        mockMvc.perform(post("/api/admin/lecturers/invite")
                .header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isNotFound());
    }

    @Test
    void invite_withoutAdminToken_returns401() throws Exception {
        Long courseId = courseRepository.findAll().get(0).getId();
        var request = new InviteRequest("Lecturer", "noaccess@stfx.ca", courseId);

        mockMvc.perform(post("/api/admin/lecturers/invite")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    // ── GET /api/admin/lecturers ─────────────────────────────────────────────

    @Test
    void listLecturers_withAdminToken_returnsAllLecturers() throws Exception {
        mockMvc.perform(get("/api/admin/lecturers")
                .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
    }

    // ── GET /api/admin/courses ───────────────────────────────────────────────

    @Test
    void listCourses_withAdminToken_returnsCourses() throws Exception {
        mockMvc.perform(get("/api/admin/courses")
                .header("Authorization", "Bearer " + adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].courseCode").isNotEmpty());
    }

    // ── GET /api/auth/invite/{token} ─────────────────────────────────────────

    @Test
    void getInviteInfo_withValidToken_returnsNameAndEmail() throws Exception {
        String token = createInviteToken("token.test@stfx.ca");

        mockMvc.perform(get("/api/auth/invite/" + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").isNotEmpty())
                .andExpect(jsonPath("$.email").value("token.test@stfx.ca"));
    }

    @Test
    void getInviteInfo_withUnknownToken_returns400() throws Exception {
        mockMvc.perform(get("/api/auth/invite/totally-made-up-token"))
                .andExpect(status().isBadRequest());
    }

    // ── POST /api/auth/invite/{token}/accept ─────────────────────────────────

    @Test
    void acceptInvite_withValidToken_setsPasswordAndReturnsJwt() throws Exception {
        String token = createInviteToken("accept.test@stfx.ca");
        var request = new AcceptInviteRequest("securepassword99");

        mockMvc.perform(post("/api/auth/invite/" + token + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("LECTURER"));

        // Verify the user is now ACTIVE with no invite token
        var user = userRepository.findByEmail("accept.test@stfx.ca");
        assertThat(user).isPresent();
        assertThat(user.get().getStatus()).isEqualTo(UserStatus.ACTIVE);
        assertThat(user.get().getInviteToken()).isNull();
        assertThat(user.get().getInviteExpiresAt()).isNull();
    }

    @Test
    void acceptInvite_withShortPassword_returns400() throws Exception {
        String token = createInviteToken("short.pass@stfx.ca");
        var request = new AcceptInviteRequest("short");

        mockMvc.perform(post("/api/auth/invite/" + token + "/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void acceptInvite_withUnknownToken_returns400() throws Exception {
        var request = new AcceptInviteRequest("validpassword");

        mockMvc.perform(post("/api/auth/invite/no-such-token/accept")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ── GET /api/lecturer/courses ─────────────────────────────────────────────

    @Test
    void getLecturerCourses_withLecturerToken_returnsAssignedCourses() throws Exception {
        mockMvc.perform(get("/api/lecturer/courses")
                .header("Authorization", "Bearer " + lecturerToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].courseCode").isNotEmpty());
    }

    @Test
    void getLecturerCourses_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/lecturer/courses"))
                .andExpect(status().isUnauthorized());
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private String adminToken() {
        return userRepository.findByEmail("admin@smartattendance.com")
                .map(jwtService::generateToken)
                .orElseThrow();
    }

    private String lecturerToken() {
        return userRepository.findByEmail("sarah.mitchell@stfx.ca")
                .map(jwtService::generateToken)
                .orElseThrow();
    }

    /**
     * Creates an INVITED lecturer with the given email and returns their invite token.
     * Uses a unique email suffix so parallel tests don't clash.
     */
    private String createInviteToken(String email) throws Exception {
        Long courseId = courseRepository.findAll().get(0).getId();
        var request = new InviteRequest("Test Lecturer", email, courseId);

        var result = mockMvc.perform(post("/api/admin/lecturers/invite")
                .header("Authorization", "Bearer " + adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();

        // Extract token from the returned inviteUrl (last path segment)
        String inviteUrl = objectMapper.readTree(
                result.getResponse().getContentAsString()).get("inviteUrl").asText();
        return inviteUrl.substring(inviteUrl.lastIndexOf('/') + 1);
    }
}
