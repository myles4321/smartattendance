package com.smartattendance.export;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.smartattendance.dto.AbsentStudentDto;
import com.smartattendance.dto.AttendancePresentRecord;
import com.smartattendance.dto.SessionReportDto;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class PdfReportExporter implements ReportExporter {

    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final Color COLOR_HEADER_BG  = new Color(37, 99, 235);
    private static final Color COLOR_PRESENT_BG = new Color(220, 252, 231);
    private static final Color COLOR_ABSENT_BG  = new Color(254, 226, 226);

    @Override
    public byte[] export(SessionReportDto report) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4);
        try {
            PdfWriter.getInstance(document, out);
            document.open();

            Font titleFont    = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.BLACK);
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 11, Color.DARK_GRAY);
            Font headerFont   = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            Font cellFont     = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);

            Paragraph title = new Paragraph("Attendance Report", titleFont);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);

            String subtitle = report.session().courseName()
                    + " (" + report.session().courseCode() + ")  -  "
                    + report.session().classDate();
            Paragraph sub = new Paragraph(subtitle, subtitleFont);
            sub.setAlignment(Element.ALIGN_CENTER);
            sub.setSpacingAfter(16f);
            document.add(sub);

            Paragraph summary = new Paragraph(
                    "Present: " + report.present().size()
                    + "   Absent: " + report.absent().size()
                    + "   Total: " + (report.present().size() + report.absent().size()),
                    subtitleFont);
            summary.setSpacingAfter(12f);
            document.add(summary);

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{3f, 2f, 3f, 2f, 1.5f});

            for (String heading : new String[]{"Student Name", "Student Number", "Check-In Time", "Method", "Status"}) {
                PdfPCell cell = new PdfPCell(new Phrase(heading, headerFont));
                cell.setBackgroundColor(COLOR_HEADER_BG);
                cell.setPadding(6);
                table.addCell(cell);
            }

            List<String[]> rows = buildRows(report);
            rows.sort(Comparator.comparing(row -> row[0]));

            for (String[] row : rows) {
                Color bg = "PRESENT".equals(row[4]) ? COLOR_PRESENT_BG : COLOR_ABSENT_BG;
                for (String value : row) {
                    PdfPCell cell = new PdfPCell(new Phrase(value, cellFont));
                    cell.setBackgroundColor(bg);
                    cell.setPadding(5);
                    table.addCell(cell);
                }
            }

            document.add(table);
        } catch (DocumentException e) {
            throw new RuntimeException("Failed to generate PDF report", e);
        } finally {
            document.close();
        }
        return out.toByteArray();
    }

    @Override
    public String contentType() {
        return "application/pdf";
    }

    @Override
    public String filename(SessionReportDto report) {
        return "attendance_"
                + report.session().courseCode().replace(" ", "-")
                + "_"
                + report.session().classDate()
                + ".pdf";
    }

    private List<String[]> buildRows(SessionReportDto report) {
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
        return rows;
    }
}
