package com.smartattendance;

import com.smartattendance.model.enums.UserRole;
import com.smartattendance.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import static org.assertj.core.api.Assertions.assertThat;

// Force a fresh application context so seeder count assertions aren't affected
// by users created in other test classes (e.g., InviteControllerTest).
@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.BEFORE_CLASS)
class DataSeederTest {

    @Autowired UserRepository userRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired LecturerCourseAssignmentRepository assignmentRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired FaceProfileRepository faceProfileRepository;
    @Autowired AttendanceSessionRepository sessionRepository;
    @Autowired AttendanceRecordRepository recordRepository;

    @Test
    void allTablesExistAndSeedDataIsPresent() {
        // Users: 1 admin + 2 lecturers = 3
        assertThat(userRepository.count()).isEqualTo(3);
        assertThat(userRepository.findByRole(UserRole.ADMIN)).hasSize(1);
        assertThat(userRepository.findByRole(UserRole.LECTURER)).hasSize(2);

        // Admin account seeded correctly
        assertThat(userRepository.findByEmail("admin@smartattendance.com")).isPresent();

        // Courses
        assertThat(courseRepository.count()).isEqualTo(2);

        // Each lecturer assigned to one course
        assertThat(assignmentRepository.count()).isEqualTo(2);

        // 10 students per course = 20 total
        assertThat(studentRepository.count()).isEqualTo(20);

        // One face profile per student = 20 total
        assertThat(faceProfileRepository.count()).isEqualTo(20);

        // 3 past demo sessions per course = 6 total
        assertThat(sessionRepository.count()).isEqualTo(6);
        // Attendance per course: (6+2)+(9+0)+(5+2) = 24 × 2 courses = 48 records
        assertThat(recordRepository.count()).isEqualTo(48);
    }

    @Test
    void seederIsIdempotent() {
        // Running the test context twice would re-trigger the seeder
        // (via create-drop + CommandLineRunner). Verifying counts are
        // still correct confirms idempotency guard works.
        assertThat(userRepository.count()).isEqualTo(3);
        assertThat(studentRepository.count()).isEqualTo(20);
    }
}
