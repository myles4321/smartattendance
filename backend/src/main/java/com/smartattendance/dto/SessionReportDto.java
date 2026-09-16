package com.smartattendance.dto;

import java.util.List;

/** Live session report returned by GET /api/lecturer/sessions/{id}/report. */
public record SessionReportDto(
        SessionDetailDto session,
        List<AttendancePresentRecord> present
) {}
