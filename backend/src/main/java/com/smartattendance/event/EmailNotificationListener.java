package com.smartattendance.event;

import com.smartattendance.model.AttendanceSession;
import com.smartattendance.model.Student;
import com.smartattendance.repository.AttendanceSessionRepository;
import com.smartattendance.repository.StudentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.event.EventListener;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnBean(JavaMailSender.class)
@RequiredArgsConstructor
@Slf4j
public class EmailNotificationListener {

    private final JavaMailSender mailSender;
    private final StudentRepository studentRepository;
    private final AttendanceSessionRepository sessionRepository;

    @Value("${mail.from:}")
    private String mailFrom;

    @EventListener
    public void onAttendanceRecorded(AttendanceRecordCreatedEvent event) {
        Student student = studentRepository.findById(event.getStudentId()).orElse(null);
        if (student == null || student.getEmail() == null || student.getEmail().isBlank()) {
            return;
        }

        AttendanceSession session = sessionRepository.findById(event.getSessionId()).orElse(null);
        if (session == null) {
            return;
        }

        String courseName = session.getCourse() != null ? session.getCourse().getName() : "your course";

        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(mailFrom);
            message.setTo(student.getEmail());
            message.setSubject("Attendance Confirmed — " + courseName);
            message.setText(
                    "Hi " + student.getName() + ",\n\n"
                    + "Your attendance has been recorded for " + courseName
                    + " on " + session.getClassDate() + ".\n\n"
                    + "Student ID: " + student.getStudentId() + "\n\n"
                    + "SmartAttendance System"
            );
            mailSender.send(message);
            log.info("Check-in confirmation email sent to {}", student.getEmail());
        } catch (MailException e) {
            log.warn("Failed to send check-in confirmation email to {}: {}", student.getEmail(), e.getMessage());
        }
    }
}
