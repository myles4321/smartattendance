package com.smartattendance.export;

import org.springframework.stereotype.Component;

@Component
public class ReportExporterFactory {

    public ReportExporter getExporter(String format) {
        return switch (format.toLowerCase()) {
            case "csv" -> new CsvReportExporter();
            case "pdf" -> new PdfReportExporter();
            default -> throw new IllegalArgumentException("Unknown export format: " + format);
        };
    }
}
