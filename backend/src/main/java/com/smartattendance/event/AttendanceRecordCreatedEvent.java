package com.smartattendance.event;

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
