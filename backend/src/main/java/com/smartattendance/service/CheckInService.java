package com.smartattendance.service;

import com.smartattendance.dto.CheckInResponse;
import com.smartattendance.dto.VerifyResponse;
import com.smartattendance.event.AttendanceRecordCreatedEvent;
import com.smartattendance.model.AttendanceRecord;
import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Student;
import com.smartattendance.model.enums.AttendanceMethod;
import com.smartattendance.model.enums.SessionStatus;
import com.smartattendance.recognition.FaceRecognitionService;
import com.smartattendance.recognition.MatchResult;
import com.smartattendance.repository.AttendanceRecordRepository;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class CheckInService {

    private final AttendanceSessionRepository sessionRepository;
    private final AttendanceRecordRepository recordRepository;
    private final StudentRepository studentRepository;
    private final FaceRecognitionService faceRecognitionService;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * Validates a QR token and returns session metadata if active.
     * Called by {@code GET /api/checkin/{token}/verify}.
     */
    @Transactional(readOnly = true)
    public VerifyResponse verifyToken(String token) {
        Optional<AttendanceSession> sessionOpt = sessionRepository.findByQrTokenWithCourse(token);
        if (sessionOpt.isEmpty()) {
            return new VerifyResponse(false, "NOT_FOUND", null, null);
        }
        AttendanceSession session = sessionOpt.get();
        if (isExpiredOrClosed(session)) {
            return new VerifyResponse(false, "EXPIRED", null, null);
        }
        return new VerifyResponse(true, null, session.getCourse().getName(), session.getId());
    }

    /**
     * Processes a face image for student check-in.
     * Called by {@code POST /api/checkin/{token}}.
     *
     * <p>Pipeline: validate token → run face recognition → check for duplicate →
     * save record → publish event.
     */
    @Transactional
    public CheckInResponse checkIn(String token, byte[] imageBytes) {
        Optional<AttendanceSession> sessionOpt = sessionRepository.findByQrTokenWithCourse(token);
        if (sessionOpt.isEmpty()) {
            return new CheckInResponse(false, "NOT_FOUND", null, false);
        }
        AttendanceSession session = sessionOpt.get();
        if (isExpiredOrClosed(session)) {
            return new CheckInResponse(false, "EXPIRED", null, false);
        }

        MatchResult matchResult = faceRecognitionService.identifyStudent(imageBytes, session.getCourse().getId());

        if (!matchResult.faceDetected()) {
            return new CheckInResponse(false, "NO_FACE_DETECTED", null, false);
        }
        if (!matchResult.matched()) {
            return new CheckInResponse(false, "NO_MATCH", null, false);
        }

        Student student = studentRepository.findById(matchResult.studentId())
                .orElseThrow(() -> {
                    // Should never happen — the matched ID came from a stored FaceProfile
                    log.error("Face match returned studentId={} but student not found in DB",
                            matchResult.studentId());
                    return new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                            "Matched student record not found");
                });

        if (recordRepository.existsBySessionIdAndStudentId(session.getId(), student.getId())) {
            return new CheckInResponse(true, null, student.getName(), true);
        }

        AttendanceRecord record = AttendanceRecord.builder()
                .session(session)
                .student(student)
                .method(AttendanceMethod.FACE_SCAN)
                .build();
        recordRepository.save(record);

        // Observer pattern: publish event — the listener logs the check-in independently
        eventPublisher.publishEvent(
                new AttendanceRecordCreatedEvent(session.getId(), student.getId(), student.getName()));

        return new CheckInResponse(true, null, student.getName(), false);
    }

    private boolean isExpiredOrClosed(AttendanceSession session) {
        return session.getStatus() == SessionStatus.CLOSED
                || session.getExpiresAt().isBefore(LocalDateTime.now());
    }
}
