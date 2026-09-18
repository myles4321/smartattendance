package com.smartattendance.event;

/**
 * Application event fired after a new {@code AttendanceRecord} is successfully saved.
 *
 * <p>Part of the <strong>Observer pattern</strong>: {@code CheckInService} publishes this event
 * via {@link org.springframework.context.ApplicationEventPublisher} without knowing what —
 * if anything — happens next. {@link AttendanceEventListener} receives it and logs the check-in.
 * The two classes are completely decoupled.
 */
public class AttendanceRecordCreatedEvent {

    private final Long sessionId;
    private final Long studentId;
    private final String studentName;

    public AttendanceRecordCreatedEvent(Long sessionId, Long studentId, String studentName) {
        this.sessionId = sessionId;
        this.studentId = studentId;
        this.studentName = studentName;
    }

    public Long getSessionId()   { return sessionId; }
    public Long getStudentId()   { return studentId; }
    public String getStudentName() { return studentName; }
}
