package com.smartattendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.dto.LoginRequest;
import com.smartattendance.repository.UserRepository;
import com.smartattendance.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Fresh context so exact-count dashboard assertions aren't affected by
// lecturer users created in InviteControllerTest.
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class AuthControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired JwtService jwtService;

    // ── Login endpoint ──────────────────────────────────────────────────────

    @Test
    void login_withValidAdminCredentials_returnsTokenAndRole() throws Exception {
        var request = new LoginRequest("admin@smartattendance.com", "admin123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.name").isNotEmpty());
    }

    @Test
    void login_withValidLecturerCredentials_returnsTokenAndLecturerRole() throws Exception {
        var request = new LoginRequest("sarah.mitchell@stfx.ca", "lecturer123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("LECTURER"));
    }

    @Test
    void login_withWrongPassword_returns401() throws Exception {
        var request = new LoginRequest("admin@smartattendance.com", "wrongpassword");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_withUnknownEmail_returns401() throws Exception {
        var request = new LoginRequest("ghost@example.com", "anything");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_withBlankEmail_returns400() throws Exception {
        var request = new LoginRequest("", "password123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void login_withInvalidEmailFormat_returns400() throws Exception {
        var request = new LoginRequest("not-an-email", "password123");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    // ── Admin dashboard endpoint ────────────────────────────────────────────

    @Test
    void dashboard_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void dashboard_withValidAdminToken_returnsStats() throws Exception {
        String token = adminToken();

        mockMvc.perform(get("/api/admin/dashboard")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lecturerCount").value(2))
                .andExpect(jsonPath("$.courseCount").value(2))
                .andExpect(jsonPath("$.studentCount").value(20));
    }

    @Test
    void dashboard_withLecturerToken_returns403() throws Exception {
        String token = lecturerToken();

        mockMvc.perform(get("/api/admin/dashboard")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void dashboard_withExpiredOrInvalidToken_returns401() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard")
                .header("Authorization", "Bearer this.is.not.a.valid.jwt"))
                .andExpect(status().isUnauthorized());
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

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
}
