package com.smartattendance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartattendance.dto.StudentDetailDto;
import com.smartattendance.model.Course;
import com.smartattendance.model.FaceProfile;
import com.smartattendance.model.Student;
import com.smartattendance.recognition.FaceDetector;
import com.smartattendance.recognition.FaceEmbeddingExtractor;
import com.smartattendance.repository.CourseRepository;
import com.smartattendance.repository.FaceProfileRepository;
import com.smartattendance.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.opencv.opencv_core.Mat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;

import static org.bytedeco.opencv.global.opencv_core.CV_8UC1;
import static org.bytedeco.opencv.global.opencv_imgcodecs.IMREAD_COLOR;
import static org.bytedeco.opencv.global.opencv_imgcodecs.imdecode;

@Service
@RequiredArgsConstructor
@Slf4j
public class AdminStudentService {

    private final StudentRepository studentRepository;
    private final CourseRepository courseRepository;
    private final FaceProfileRepository faceProfileRepository;
    private final FaceDetector faceDetector;
    private final FaceEmbeddingExtractor faceEmbeddingExtractor;
    private final ObjectMapper objectMapper;

    @Transactional
    public StudentDetailDto registerStudent(String name, String email,
                                            Long courseId, byte[] photoBytes) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Course not found"));

        // Save once with a temporary placeholder so we can derive the student number from the DB id
        Student student = studentRepository.save(Student.builder()
                .name(name)
                .studentId("_pending_")
                .email(email != null ? email : "")
                .course(course)
                .build());

        String studentNumber = "B" + String.format("%08d", student.getId());
        student.setStudentId(studentNumber);
        student = studentRepository.save(student);

        boolean hasFaceProfile = tryComputeEmbedding(student, photoBytes);

        return new StudentDetailDto(
                student.getId(), name, studentNumber, email,
                courseId, course.getName(), course.getCourseCode(),
                hasFaceProfile);
    }

    @Transactional
    public StudentDetailDto updatePhoto(Long studentId, byte[] photoBytes) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Student not found"));

        faceProfileRepository.findByStudentId(studentId).ifPresent(faceProfileRepository::delete);
        faceProfileRepository.flush();

        boolean hasFaceProfile = tryComputeEmbedding(student, photoBytes);

        Course course = student.getCourse();
        return new StudentDetailDto(
                student.getId(), student.getName(), student.getStudentId(), student.getEmail(),
                course.getId(), course.getName(), course.getCourseCode(),
                hasFaceProfile);
    }

    @Transactional(readOnly = true)
    public List<StudentDetailDto> listAllStudents() {
        List<Student> students = studentRepository.findAllWithCourse();
        if (students.isEmpty()) return List.of();

        var studentIds = students.stream().map(Student::getId).toList();
        var withProfile = faceProfileRepository.findStudentIdsWithProfileIn(studentIds);

        return students.stream()
                .map(s -> new StudentDetailDto(
                        s.getId(),
                        s.getName(),
                        s.getStudentId(),
                        s.getEmail(),
                        s.getCourse().getId(),
                        s.getCourse().getName(),
                        s.getCourse().getCourseCode(),
                        withProfile.contains(s.getId())))
                .toList();
    }

    private boolean tryComputeEmbedding(Student student, byte[] photoBytes) {
        if (photoBytes == null || photoBytes.length == 0) {
            log.warn("AdminStudentService: no photo bytes for student {} — skipping embedding.", student.getId());
            return false;
        }
        if (!faceDetector.isAvailable() || !faceEmbeddingExtractor.isAvailable()) {
            log.warn("AdminStudentService: face recognition models not loaded — storing profile without embedding.");
            saveFaceProfile(student, null);
            return true; // profile created, embedding pending
        }

        Mat image = decodeBytes(photoBytes);
        if (image.empty()) {
            image.release();
            log.warn("AdminStudentService: could not decode photo for student {}.", student.getId());
            return false;
        }

        try {
            FaceDetector.DetectionResult detection = faceDetector.detect(image);
            if (detection == null) {
                log.warn("AdminStudentService: no face detected in photo for student {} — no embedding stored.", student.getId());
                return false;
            }

            float[] embedding;
            try {
                embedding = faceEmbeddingExtractor.extractEmbedding(detection.processedImage(), detection.faceRow());
            } finally {
                detection.processedImage().release();
                detection.faceRow().release();
            }

            if (embedding.length == 0) {
                log.warn("AdminStudentService: embedding extraction returned empty array for student {}.", student.getId());
                return false;
            }

            Float[] boxed = new Float[embedding.length];
            for (int i = 0; i < embedding.length; i++) boxed[i] = embedding[i];

            String embeddingJson = objectMapper.writeValueAsString(Arrays.asList(boxed));
            saveFaceProfile(student, embeddingJson);
            log.info("AdminStudentService: embedding stored for student {} ({})", student.getId(), student.getStudentId());
            return true;
        } catch (Exception e) {
            log.error("AdminStudentService: failed to compute embedding for student {}", student.getId(), e);
            return false;
        } finally {
            image.release();
        }
    }

    private void saveFaceProfile(Student student, String embeddingJson) {
        FaceProfile profile = FaceProfile.builder()
                .student(student)
                .embeddingJson(embeddingJson)
                .build();
        faceProfileRepository.save(profile);
    }

    private Mat decodeBytes(byte[] bytes) {
        BytePointer ptr  = new BytePointer(bytes);
        Mat rawData = new Mat(1, bytes.length, CV_8UC1, ptr);
        Mat decoded = imdecode(rawData, IMREAD_COLOR);
        rawData.release();
        return decoded;
    }
}
