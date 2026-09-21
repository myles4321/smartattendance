package com.smartattendance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.model.AttendanceRecord;
import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Course;
import com.smartattendance.model.Student;
import com.smartattendance.model.enums.AttendanceMethod;
import com.smartattendance.repository.AttendanceRecordRepository;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.StudentRepository;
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
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Fresh context so attendance records created here don't bleed into other test classes
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class ReportControllerTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired AttendanceSessionRepository sessionRepository;
    @Autowired AttendanceRecordRepository recordRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired JwtService jwtService;

    // ── GET /api/lecturer/sessions/{id}/report ────────────────────────────────

    @Test
    void getReport_withOwningLecturer_returnsPresentAndAbsentLists() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(30));

        mockMvc.perform(get("/api/lecturer/sessions/" + sessionId + "/report")
                        .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.session.id").value(sessionId))
                .andExpect(jsonPath("$.present").isArray())
                .andExpect(jsonPath("$.absent").isArray())
                // All 10 seeded students should be absent initially
                .andExpect(jsonPath("$.absent.length()").value(10));
    }

    @Test
    void getReport_withWrongLecturer_returns403() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(31));

        mockMvc.perform(get("/api/lecturer/sessions/" + sessionId + "/report")
                        .header("Authorization", "Bearer " + jamesToken()))
                .andExpect(status().isForbidden());
    }

    // ── POST /api/lecturer/sessions/{id}/override ─────────────────────────────

    @Test
    void override_markPresent_movesStudentFromAbsentToPresent() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(32));
        Long studentId = firstStudentInSarahCourse();

        String body = objectMapper.writeValueAsString(
                Map.of("studentId", studentId, "action", "MARK_PRESENT"));

        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/override")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.present.length()").value(1))
                .andExpect(jsonPath("$.absent.length()").value(9))
                .andExpect(jsonPath("$.present[0].method").value("MANUAL"));
    }

    @Test
    void override_markAbsent_removesExistingRecord() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(33));
        Student student = studentRepository.findByCourseId(sarahCourseId()).get(0);
        AttendanceSession session = sessionRepository.findById(sessionId).orElseThrow();

        // Seed a MANUAL record directly
        recordRepository.save(AttendanceRecord.builder()
                .session(session)
                .student(student)
                .method(AttendanceMethod.MANUAL)
                .build());

        String body = objectMapper.writeValueAsString(
                Map.of("studentId", student.getId(), "action", "MARK_ABSENT"));

        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/override")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.present.length()").value(0))
                .andExpect(jsonPath("$.absent.length()").value(10));
    }

    @Test
    void override_markPresent_isIdempotent_whenAlreadyPresent() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(34));
        Long studentId = firstStudentInSarahCourse();

        String body = objectMapper.writeValueAsString(
                Map.of("studentId", studentId, "action", "MARK_PRESENT"));

        // First call
        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/override")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.present.length()").value(1));

        // Second call — should not create a duplicate
        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/override")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.present.length()").value(1));
    }

    @Test
    void override_withWrongLecturer_returns403() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(35));
        Long studentId = firstStudentInSarahCourse();

        String body = objectMapper.writeValueAsString(
                Map.of("studentId", studentId, "action", "MARK_PRESENT"));

        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/override")
                        .header("Authorization", "Bearer " + jamesToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void override_withUnknownAction_returns400() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(36));
        Long studentId = firstStudentInSarahCourse();

        String body = objectMapper.writeValueAsString(
                Map.of("studentId", studentId, "action", "INVALID_ACTION"));

        mockMvc.perform(post("/api/lecturer/sessions/" + sessionId + "/override")
                        .header("Authorization", "Bearer " + sarahToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    // ── GET /api/lecturer/sessions/{id}/export ────────────────────────────────

    @Test
    void exportCsv_returnsTextCsvWithAttachmentHeader() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(37));

        mockMvc.perform(get("/api/lecturer/sessions/" + sessionId + "/export?format=csv")
                        .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.parseMediaType("text/csv")))
                .andExpect(header().string("Content-Disposition",
                        startsWith("attachment; filename=")));
    }

    @Test
    void exportCsv_containsHeaderRowAndAllStudents() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(38));

        String csv = mockMvc.perform(
                        get("/api/lecturer/sessions/" + sessionId + "/export?format=csv")
                                .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // Must have header row
        org.junit.jupiter.api.Assertions.assertTrue(
                csv.contains("Student Name,Student Number,Check-In Time,Method,Status"),
                "CSV missing header row");

        // All 10 seeded students — all absent initially
        long absentRows = csv.lines()
                .filter(line -> line.endsWith(",ABSENT"))
                .count();
        org.junit.jupiter.api.Assertions.assertEquals(10, absentRows,
                "Expected 10 absent rows in CSV");
    }

    @Test
    void exportUnknownFormat_returns400() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(39));

        mockMvc.perform(get("/api/lecturer/sessions/" + sessionId + "/export?format=pdf")
                        .header("Authorization", "Bearer " + sarahToken()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exportCsv_withWrongLecturer_returns403() throws Exception {
        Long sessionId = createSarahSession(LocalDate.now().plusDays(40));

        mockMvc.perform(get("/api/lecturer/sessions/" + sessionId + "/export?format=csv")
                        .header("Authorization", "Bearer " + jamesToken()))
                .andExpect(status().isForbidden());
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

    private Long firstStudentInSarahCourse() {
        return studentRepository.findByCourseId(sarahCourseId()).get(0).getId();
    }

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
}
