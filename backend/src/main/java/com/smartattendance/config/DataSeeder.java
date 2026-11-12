package com.smartattendance.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.model.*;
import com.smartattendance.model.enums.AttendanceMethod;
import com.smartattendance.model.enums.SessionStatus;
import com.smartattendance.model.enums.UserRole;
import com.smartattendance.model.enums.UserStatus;
import com.smartattendance.recognition.FaceDetector;
import com.smartattendance.recognition.FaceEmbeddingExtractor;
import com.smartattendance.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.bytedeco.opencv.global.opencv_core.CV_8UC1;
import static org.bytedeco.opencv.global.opencv_imgcodecs.IMREAD_COLOR;
import static org.bytedeco.opencv.global.opencv_imgcodecs.imdecode;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final CourseRepository courseRepository;
    private final LecturerCourseAssignmentRepository assignmentRepository;
    private final StudentRepository studentRepository;
    private final FaceProfileRepository faceProfileRepository;
    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final PasswordEncoder passwordEncoder;
    private final FaceDetector faceDetector;
    private final FaceEmbeddingExtractor faceEmbeddingExtractor;
    private final ObjectMapper objectMapper;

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
        User sarah = seedLecturer("Dr. Sarah Mitchell", "sarah.mitchell@stfx.ca", softwareEngineering);
        User james = seedLecturer("Dr. James Okafor", "james.okafor@stfx.ca", dataStructures);
        seedStudents(softwareEngineering);
        seedStudents(dataStructures);
        seedPastSessions(softwareEngineering, sarah);
        seedPastSessions(dataStructures, james);

        log.info("Seed data complete: 1 admin, 2 lecturers, 2 courses, 20 students, 20 face profiles, 6 past sessions.");

        computeEmbeddings();
    }

    private void computeEmbeddings() {
        if (!faceDetector.isAvailable() || !faceEmbeddingExtractor.isAvailable()) {
            log.info("Face recognition models not loaded — skipping embedding computation. " +
                     "Add model files to the models/ directory to enable this.");
            return;
        }

        List<FaceProfile> profiles = faceProfileRepository.findAll();
        int computed = 0;
        int skipped  = 0;

        for (FaceProfile profile : profiles) {
            if (profile.getReferenceImagePath() == null || profile.getReferenceImagePath().isBlank()) {
                skipped++;
                continue;
            }

            File imageFile = new File(profile.getReferenceImagePath());
            if (!imageFile.exists()) {
                log.debug("Reference image not found for student {} at '{}' — skipping.",
                        profile.getStudent().getId(), profile.getReferenceImagePath());
                skipped++;
                continue;
            }

            try {
                byte[] imageBytes = Files.readAllBytes(imageFile.toPath());
                BytePointer ptr = new BytePointer(imageBytes);
                Mat rawData = new Mat(1, imageBytes.length, CV_8UC1, ptr);
                Mat image = imdecode(rawData, IMREAD_COLOR);
                rawData.release();

                if (image.empty()) {
                    log.warn("Could not decode reference image for student {} — skipping.",
                            profile.getStudent().getId());
                    skipped++;
                    continue;
                }

                FaceDetector.DetectionResult detection = faceDetector.detect(image);
                image.release();
                if (detection == null) {
                    log.info("No face detected in reference photo for student {} — skipping.",
                            profile.getStudent().getId());
                    skipped++;
                    continue;
                }

                float[] embedding;
                try {
                    embedding = faceEmbeddingExtractor.extractEmbedding(detection.processedImage(), detection.faceRow());
                } finally {
                    detection.processedImage().release();
                    detection.faceRow().release();
                }

                // Log first 4 values so we can compare with live check-in embeddings
                if (embedding.length > 0) {
                    log.info("Ref embedding student={} dim={} first4=[{},{},{},{}]",
                            profile.getStudent().getId(),
                            embedding.length,
                            String.format("%.4f", embedding[0]),
                            String.format("%.4f", embedding.length > 1 ? embedding[1] : 0f),
                            String.format("%.4f", embedding.length > 2 ? embedding[2] : 0f),
                            String.format("%.4f", embedding.length > 3 ? embedding[3] : 0f));
                }
                profile.setEmbeddingJson(objectMapper.writeValueAsString(embedding));
                faceProfileRepository.save(profile);
                computed++;

            } catch (Exception e) {
                log.warn("Failed to compute embedding for student {}",
                        profile.getStudent().getId(), e);
                skipped++;
            }
        }

        log.info("Embedding computation complete: {} computed, {} skipped.", computed, skipped);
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

    private User seedLecturer(String name, String email, Course course) {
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
        return lecturer;
    }

    /**
     * Seeds 3 past CLOSED sessions for the given course with realistic attendance records.
     *   Session 1 (-7 days):  8 present (6 FACE_SCAN + 2 MANUAL), 2 absent
     *   Session 2 (-14 days): 9 present (all FACE_SCAN), 1 absent
     *   Session 3 (-21 days): 7 present (5 FACE_SCAN + 2 MANUAL), 3 absent
     */
    private void seedPastSessions(Course course, User lecturer) {
        List<Student> students = studentRepository.findByCourseId(course.getId());
        if (students.isEmpty()) return;

        int[][] presentCounts = {{6, 2}, {9, 0}, {5, 2}}; // {faceScan, manual} — totals: 8, 9, 7 present
        int[] daysAgo = {7, 14, 21};

        for (int i = 0; i < 3; i++) {
            LocalDate classDate = LocalDate.now().minusDays(daysAgo[i]);
            LocalDateTime sessionTime = classDate.atTime(9, 0);

            AttendanceSession session = AttendanceSession.builder()
                    .course(course)
                    .createdBy(lecturer)
                    .classDate(classDate)
                    .qrToken(UUID.randomUUID().toString())
                    .expiresAt(sessionTime.plusMinutes(15))
                    .status(SessionStatus.CLOSED)
                    .build();
            sessionRepository.save(session);

            int faceScanCount = presentCounts[i][0];
            int manualCount   = presentCounts[i][1];

            for (int j = 0; j < faceScanCount; j++) {
                recordRepository.save(AttendanceRecord.builder()
                        .session(session)
                        .student(students.get(j))
                        .method(AttendanceMethod.FACE_SCAN)
                        .build());
            }
            for (int j = faceScanCount; j < faceScanCount + manualCount; j++) {
                recordRepository.save(AttendanceRecord.builder()
                        .session(session)
                        .student(students.get(j))
                        .method(AttendanceMethod.MANUAL)
                        .build());
            }
        }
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
                new String[]{"Myles Johnson",         "B00200001", "myles.johnson@stfx.ca"}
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
