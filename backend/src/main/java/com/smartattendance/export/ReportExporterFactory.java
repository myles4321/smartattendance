package com.smartattendance.export;

import org.springframework.stereotype.Component;

/**
 * Factory pattern: resolves the correct {@link ReportExporter} for a given format string.
 *
 * <p>Adding a new format (e.g. PDF) requires only:
 * <ol>
 *   <li>A new {@code PdfReportExporter implements ReportExporter}</li>
 *   <li>A new {@code case "pdf"} here</li>
 * </ol>
 * No changes to the controller are needed.
 *
 * @throws IllegalArgumentException for any unrecognised format string
 */
@Component
public class ReportExporterFactory {

    public ReportExporter getExporter(String format) {
        return switch (format.toLowerCase()) {
            case "csv" -> new CsvReportExporter();
            default -> throw new IllegalArgumentException("Unknown export format: " + format);
        };
    }
}
