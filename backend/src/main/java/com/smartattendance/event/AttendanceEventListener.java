package com.smartattendance.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Listens for {@link AttendanceRecordCreatedEvent} and logs each successful check-in.
 *
 * <p>Part of the <strong>Observer pattern</strong>: this listener is completely decoupled from
 * {@code CheckInService}. The service fires an event; this class reacts — neither knows about
 * the other directly. Additional listeners (e.g. email notifications, analytics) could be added
 * here without touching the check-in logic.
 */
@Component
@Slf4j
public class AttendanceEventListener {

    @EventListener
    public void onAttendanceRecorded(AttendanceRecordCreatedEvent event) {
        log.info("Check-in recorded: student {} (id={}) checked in to session {}",
                event.getStudentName(), event.getStudentId(), event.getSessionId());
    }
}
