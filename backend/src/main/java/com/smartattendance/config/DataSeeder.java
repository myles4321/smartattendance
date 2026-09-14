package com.smartattendance.config;

import com.smartattendance.model.*;
import com.smartattendance.model.enums.UserRole;
import com.smartattendance.model.enums.UserStatus;
import com.smartattendance.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final LecturerCourseAssignmentRepository assignmentRepository;
    private final StudentRepository studentRepository;
    private final FaceProfileRepository faceProfileRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        // Idempotent: skip entirely if the admin account already exists
        if (userRepository.findByEmail("admin@smartattendance.com").isPresent()) {
            log.info("Seed data already present — skipping.");
            return;
        }

        log.info("Seeding initial data...");

        seedAdmin();
        Course softwareEngineering = seedCourse("Software Engineering", "CSCI-401");
        Course dataStructures = seedCourse("Data Structures & Algorithms", "CSCI-301");
        seedLecturer("Dr. Sarah Mitchell", "sarah.mitchell@stfx.ca", softwareEngineering);
        seedLecturer("Dr. James Okafor", "james.okafor@stfx.ca", dataStructures);
        seedStudents(softwareEngineering);
        seedStudents(dataStructures);

        log.info("Seed data complete: 1 admin, 2 lecturers, 2 courses, 20 students, 20 face profiles.");
    }

    private void seedAdmin() {
        User admin = User.builder()
                .name("System Admin")
                .email("admin@smartattendance.com")
                .passwordHash(passwordEncoder.encode("admin123"))
                .role(UserRole.ADMIN)
                .status(UserStatus.ACTIVE)
                .build();
        userRepository.save(admin);
    }

    private Course seedCourse(String name, String courseCode) {
        Course course = Course.builder()
                .name(name)
                .courseCode(courseCode)
                .build();
        return courseRepository.save(course);
    }

    private void seedLecturer(String name, String email, Course course) {
        User lecturer = User.builder()
                .name(name)
                .email(email)
                .passwordHash(passwordEncoder.encode("lecturer123"))
                .role(UserRole.LECTURER)
                .status(UserStatus.ACTIVE)
                .build();
        userRepository.save(lecturer);

        LecturerCourseAssignment assignment = LecturerCourseAssignment.builder()
                .lecturer(lecturer)
                .course(course)
                .build();
        assignmentRepository.save(assignment);
    }

    private void seedStudents(Course course) {
        List<String[]> studentData = course.getCourseCode().equals("CSCI-401")
                ? softwareEngineeringStudents()
                : dataStructuresStudents();

        for (String[] row : studentData) {
            String name = row[0];
            String studentId = row[1];
            String email = row[2];

            Student student = Student.builder()
                    .name(name)
                    .studentId(studentId)
                    .email(email)
                    .course(course)
                    .build();
            studentRepository.save(student);

            FaceProfile profile = FaceProfile.builder()
                    .student(student)
                    .embeddingJson(null)  // populated in Phase 6 when model files are added
                    .referenceImagePath("models/faces/" + studentId + ".jpg")
                    .build();
            faceProfileRepository.save(profile);
        }
    }

    private List<String[]> softwareEngineeringStudents() {
        return List.of(
                new String[]{"Emma Thompson",      "B00100001", "emma.thompson@stfx.ca"},
                new String[]{"Liam Patel",          "B00100002", "liam.patel@stfx.ca"},
                new String[]{"Sophia Okonkwo",      "B00100003", "sophia.okonkwo@stfx.ca"},
                new String[]{"Noah Beaumont",       "B00100004", "noah.beaumont@stfx.ca"},
                new String[]{"Aisha Mensah",        "B00100005", "aisha.mensah@stfx.ca"},
                new String[]{"Carlos Rivera",       "B00100006", "carlos.rivera@stfx.ca"},
                new String[]{"Priya Sharma",        "B00100007", "priya.sharma@stfx.ca"},
                new String[]{"James Adeyemi",       "B00100008", "james.adeyemi@stfx.ca"},
                new String[]{"Mei-Lin Chen",        "B00100009", "meilin.chen@stfx.ca"},
                new String[]{"Oliver Tremblay",     "B00100010", "oliver.tremblay@stfx.ca"}
        );
    }

    private List<String[]> dataStructuresStudents() {
        return List.of(
                new String[]{"Fatima Al-Rashid",    "B00100011", "fatima.alrashid@stfx.ca"},
                new String[]{"Marcus Johnson",      "B00100012", "marcus.johnson@stfx.ca"},
                new String[]{"Yuki Tanaka",         "B00100013", "yuki.tanaka@stfx.ca"},
                new String[]{"Amara Diallo",        "B00100014", "amara.diallo@stfx.ca"},
                new String[]{"Daniel Kowalski",     "B00100015", "daniel.kowalski@stfx.ca"},
                new String[]{"Isabella Santos",     "B00100016", "isabella.santos@stfx.ca"},
                new String[]{"Kwame Asante",        "B00100017", "kwame.asante@stfx.ca"},
                new String[]{"Hannah Mueller",      "B00100018", "hannah.mueller@stfx.ca"},
                new String[]{"Raj Krishnamurthy",   "B00100019", "raj.krishnamurthy@stfx.ca"},
                new String[]{"Chloe Bergeron",      "B00100020", "chloe.bergeron@stfx.ca"}
        );
    }
}
