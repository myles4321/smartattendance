package com.smartattendance.dto;

import java.util.List;

/** Full attendance report returned by GET /api/lecturer/sessions/{id}/report. */
public record SessionReportDto(
        SessionDetailDto session,
        List<AttendancePresentRecord> present,
        List<AbsentStudentDto> absent
) {}
