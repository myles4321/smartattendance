package com.smartattendance.export;

import com.smartattendance.dto.AbsentStudentDto;
import com.smartattendance.dto.AttendancePresentRecord;
import com.smartattendance.dto.SessionReportDto;

import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Exports an attendance report as a UTF-8 CSV file.
 * Includes all students (present + absent), sorted alphabetically by name.
 * Columns: Student Name, Student Number, Check-In Time, Method, Status.
 */
public class CsvReportExporter implements ReportExporter {

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Override
    public byte[] export(SessionReportDto report) {
        StringBuilder csv = new StringBuilder();
        csv.append("Student Name,Student Number,Check-In Time,Method,Status\n");

        // Merge present and absent into one sorted list
        List<String[]> rows = new ArrayList<>();
        for (AttendancePresentRecord p : report.present()) {
            rows.add(new String[]{
                    p.name(),
                    p.studentNumber(),
                    p.checkInTime() != null ? p.checkInTime().format(TIME_FORMAT) : "",
                    p.method(),
                    "PRESENT"
            });
        }
        for (AbsentStudentDto a : report.absent()) {
            rows.add(new String[]{a.name(), a.studentNumber(), "", "", "ABSENT"});
        }
        rows.sort(Comparator.comparing(row -> row[0]));

        for (String[] row : rows) {
            for (int i = 0; i < row.length; i++) {
                if (i > 0) csv.append(',');
                csv.append(escapeCsv(row[i]));
            }
            csv.append('\n');
        }

        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String contentType() {
        return "text/csv; charset=UTF-8";
    }

    @Override
    public String filename(SessionReportDto report) {
        return "attendance_"
                + report.session().courseCode().replace(" ", "-")
                + "_"
                + report.session().classDate()
                + ".csv";
    }

    /** Wraps value in double-quotes if it contains a comma, quote, or newline. */
    private String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
