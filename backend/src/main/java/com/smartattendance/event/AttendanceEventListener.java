package com.smartattendance.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class AttendanceEventListener {

    @EventListener
    public void onAttendanceRecorded(AttendanceRecordCreatedEvent event) {
        log.info("Check-in recorded: student {} (id={}) checked in to session {}",
                event.getStudentName(), event.getStudentId(), event.getSessionId());
    }
}
