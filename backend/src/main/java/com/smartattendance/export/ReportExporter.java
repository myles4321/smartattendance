package com.smartattendance.export;

import com.smartattendance.dto.SessionReportDto;

/**
 * Strategy interface for exporting attendance reports.
 * Implement this interface to add a new export format (e.g. PDF).
 * The factory routes to the correct implementation by format string.
 */
public interface ReportExporter {

    /** Serialises the report to raw bytes in this format. */
    byte[] export(SessionReportDto report);

    /** Returns the MIME content-type for the HTTP response (e.g. "text/csv; charset=UTF-8"). */
    String contentType();

    /** Returns a suggested download filename (e.g. "attendance_CSCI-401_2025-09-18.csv"). */
    String filename(SessionReportDto report);
}
