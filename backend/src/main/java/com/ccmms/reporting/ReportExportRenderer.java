package com.ccmms.reporting;

import com.ccmms.academics.AcademicsDtos.StudentSemesterAcademicsDto;
import com.ccmms.academics.AcademicsDtos.StudentSubjectSummaryDto;
import com.ccmms.reporting.ReportingDtos.DevelopmentSummaryRow;
import com.ccmms.reporting.ReportingDtos.EnrollmentSummaryRow;
import com.ccmms.reporting.ReportingDtos.MentoringSummaryRow;
import com.ccmms.reporting.ReportingDtos.StudentSummaryReportDto;
import com.ccmms.reporting.ReportingDtos.SummaryMetric;
import com.ccmms.reporting.ReportingDtos.TabularReportDto;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Renders scoped tabular reports and student summary reports to Excel (.xlsx via Apache POI)
 * and PDF (.pdf via Apache PDFBox). Never includes restricted sensitive fields.
 */
@Component
public class ReportExportRenderer {

    private static final float MARGIN = 36f;

    public byte[] toExcel(TabularReportDto report) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = boldStyle(workbook);
            Sheet sheet = workbook.createSheet(safeSheetName(report.title()));

            int r = 0;
            Row titleRow = sheet.createRow(r++);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(report.title());
            titleCell.setCellStyle(bold);

            Row scopeRow = sheet.createRow(r++);
            scopeRow.createCell(0).setCellValue("Scope:");
            scopeRow.getCell(0).setCellStyle(bold);
            scopeRow.createCell(1).setCellValue(report.scopeLabel());

            for (String note : report.policyNotes()) {
                Row noteRow = sheet.createRow(r++);
                noteRow.createCell(0).setCellValue(note);
            }

            if (!report.metrics().isEmpty()) {
                Row metricRow = sheet.createRow(r++);
                int c = 0;
                for (SummaryMetric metric : report.metrics()) {
                    metricRow.createCell(c++).setCellValue(metric.label() + ": " + metric.value());
                }
            }

            r++;
            Row header = sheet.createRow(r++);
            for (int c = 0; c < report.columns().size(); c++) {
                Cell cell = header.createCell(c);
                cell.setCellValue(report.columns().get(c));
                cell.setCellStyle(bold);
                sheet.setColumnWidth(c, 22 * 256);
            }

            for (List<String> rowValues : report.rows()) {
                Row row = sheet.createRow(r++);
                for (int c = 0; c < rowValues.size(); c++) {
                    row.createCell(c).setCellValue(rowValues.get(c) == null ? "" : rowValues.get(c));
                }
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate Excel report", ex);
        }
    }

    public byte[] toPdf(TabularReportDto report) {
        List<String> lines = new ArrayList<>();
        lines.add("Scope: " + report.scopeLabel());
        lines.add("Generated: " + report.generatedAt());
        for (String note : report.policyNotes()) {
            lines.add("Policy: " + note);
        }
        if (!report.metrics().isEmpty()) {
            StringBuilder summary = new StringBuilder("Summary: ");
            for (int i = 0; i < report.metrics().size(); i++) {
                SummaryMetric m = report.metrics().get(i);
                if (i > 0) summary.append(" | ");
                summary.append(m.label()).append(" = ").append(m.value());
            }
            lines.add(summary.toString());
        }
        lines.add("");

        lines.add(String.join(" | ", report.columns()));
        lines.add("-".repeat(120));

        if (report.rows().isEmpty()) {
            lines.add("No records in the selected scope.");
        } else {
            for (List<String> row : report.rows()) {
                List<String> cells = new ArrayList<>(row.size());
                for (String value : row) {
                    cells.add(value == null || value.isBlank() ? "-" : value);
                }
                lines.add(String.join(" | ", cells));
            }
        }

        return renderPdfLines(report.title(), lines, true);
    }

    public byte[] studentSummaryToExcel(StudentSummaryReportDto summary) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle bold = boldStyle(workbook);

            Sheet overview = workbook.createSheet("Summary");
            int r = 0;
            Row h = overview.createRow(r++);
            Cell hc = h.createCell(0);
            hc.setCellValue("Individual Student Summary Report");
            hc.setCellStyle(bold);

            r = addKeyVal(overview, r, bold, "Student Name", summary.fullName());
            r = addKeyVal(overview, r, bold, "Admission No", summary.admissionNumber());
            r = addKeyVal(overview, r, bold, "Active Class", summary.activeClassName());
            r = addKeyVal(overview, r, bold, "Roll No", summary.rollNumber());
            r = addKeyVal(
                    overview,
                    r,
                    bold,
                    "Official Attendance",
                    summary.overallAttendance().officialPercentage() == null
                            ? "Not marked"
                            : summary.overallAttendance().officialPercentage().toPlainString() + "%");
            r = addKeyVal(
                    overview,
                    r,
                    bold,
                    "Verified CGPA",
                    summary.academics().cgpa() == null
                            ? "Pending"
                            : summary.academics().cgpa().toPlainString());
            addKeyVal(
                    overview,
                    r,
                    bold,
                    "Open Backlogs",
                    String.valueOf(summary.academics().openBacklogCount()));
            overview.setColumnWidth(0, 24 * 256);
            overview.setColumnWidth(1, 36 * 256);

            Sheet acadSheet = workbook.createSheet("Academics");
            int ar = 0;
            Row ah = acadSheet.createRow(ar++);
            String[] acadCols = {"Class", "Subject Code", "Subject", "Credits", "Overall %", "Grade", "Result"};
            for (int c = 0; c < acadCols.length; c++) {
                Cell cell = ah.createCell(c);
                cell.setCellValue(acadCols[c]);
                cell.setCellStyle(bold);
                acadSheet.setColumnWidth(c, 20 * 256);
            }
            for (StudentSemesterAcademicsDto sem : summary.academics().semesters()) {
                for (StudentSubjectSummaryDto sub : sem.subjects()) {
                    Row row = acadSheet.createRow(ar++);
                    row.createCell(0).setCellValue(sem.classSectionName());
                    row.createCell(1).setCellValue(sub.subjectCode());
                    row.createCell(2).setCellValue(sub.subjectName());
                    row.createCell(3).setCellValue(sub.credits().doubleValue());
                    row.createCell(4).setCellValue(sub.percentage() == null ? "-" : sub.percentage().toPlainString());
                    row.createCell(5).setCellValue(sub.letterGrade() == null ? "-" : sub.letterGrade());
                    row.createCell(6).setCellValue(!sub.evaluated() ? "Pending" : sub.passed() ? "Pass" : "Backlog");
                }
            }

            Sheet devSheet = workbook.createSheet("Development & Mentoring");
            int dr = 0;
            Row dh = devSheet.createRow(dr++);
            String[] devCols = {"Type", "Title / Date", "Organization / Meeting", "Outcome / Status", "Details"};
            for (int c = 0; c < devCols.length; c++) {
                Cell cell = dh.createCell(c);
                cell.setCellValue(devCols[c]);
                cell.setCellStyle(bold);
                devSheet.setColumnWidth(c, 24 * 256);
            }
            for (DevelopmentSummaryRow d : summary.developmentRecords()) {
                Row row = devSheet.createRow(dr++);
                row.createCell(0).setCellValue("DEV: " + d.category().name());
                row.createCell(1).setCellValue(d.title());
                row.createCell(2).setCellValue(d.organization() == null ? "-" : d.organization());
                row.createCell(3).setCellValue(d.outcome() == null ? "-" : d.outcome());
                row.createCell(4).setCellValue(d.published() ? "Published" : "Draft");
            }
            for (MentoringSummaryRow m : summary.mentoringSessions()) {
                Row row = devSheet.createRow(dr++);
                row.createCell(0).setCellValue("MENTORING");
                row.createCell(1).setCellValue(m.sessionDate().toString());
                row.createCell(2).setCellValue(m.meetingType().name());
                row.createCell(3).setCellValue(m.status().name());
                row.createCell(4).setCellValue(m.studentActionPlan() == null ? "-" : m.studentActionPlan());
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate student summary Excel", ex);
        }
    }

    public byte[] studentSummaryToPdf(StudentSummaryReportDto summary) {
        List<String> lines = new ArrayList<>();
        lines.add("Student: " + summary.fullName() + " | Admission: " + summary.admissionNumber());
        lines.add("Active Class: " + summary.activeClassName() + " | Roll No: " + summary.rollNumber());
        lines.add("Official Attendance: "
                + (summary.overallAttendance().officialPercentage() == null
                        ? "Not marked"
                        : summary.overallAttendance().officialPercentage().toPlainString() + "%")
                + " (P=" + summary.overallAttendance().presentCount()
                + ", A=" + summary.overallAttendance().absentCount()
                + ", L=" + summary.overallAttendance().approvedLeaveCount()
                + ", H=" + summary.overallAttendance().holidayCount() + ")");
        lines.add("Academics: CGPA="
                + (summary.academics().cgpa() == null ? "Pending" : summary.academics().cgpa().toPlainString())
                + " | Credits=" + summary.academics().earnedCredits() + "/" + summary.academics().totalCredits()
                + " | Open Backlogs=" + summary.academics().openBacklogCount());
        lines.add("");

        lines.add("ENROLLMENT HISTORY");
        for (EnrollmentSummaryRow e : summary.enrollments()) {
            lines.add(" - " + e.className() + " | Roll " + e.rollNumber() + " | " + (e.active() ? "Active" : "Completed"));
        }
        lines.add("");

        lines.add("SEMESTER ACADEMICS");
        for (StudentSemesterAcademicsDto sem : summary.academics().semesters()) {
            lines.add(" * " + sem.classSectionName() + " (SGPA: "
                    + (sem.sgpa() == null ? "Pending" : sem.sgpa().toPlainString()) + ")");
            for (StudentSubjectSummaryDto sub : sem.subjects()) {
                lines.add("   - " + sub.subjectCode() + " " + sub.subjectName()
                        + ": " + (sub.evaluated() ? sub.percentage() + "% (" + sub.letterGrade() + ")" : "Pending"));
            }
        }
        lines.add("");

        lines.add("MENTORING ACTION PLANS (PRIVATE INTERNAL NOTES EXCLUDED)");
        if (summary.mentoringSessions().isEmpty()) {
            lines.add(" - None recorded");
        } else {
            for (MentoringSummaryRow m : summary.mentoringSessions()) {
                lines.add(" - " + m.sessionDate() + " [" + m.status() + "] "
                        + (m.studentActionPlan() == null ? "-" : m.studentActionPlan()));
            }
        }
        lines.add("");

        lines.add("STUDENT DEVELOPMENT PORTFOLIO");
        if (summary.developmentRecords().isEmpty()) {
            lines.add(" - None recorded");
        } else {
            for (DevelopmentSummaryRow d : summary.developmentRecords()) {
                lines.add(" - [" + d.category() + "] " + d.title()
                        + (d.organization() == null ? "" : " @ " + d.organization())
                        + (d.outcome() == null ? "" : " (" + d.outcome() + ")"));
            }
        }

        return renderPdfLines("Student Summary Report", lines, false);
    }

    private byte[] renderPdfLines(String title, List<String> lines, boolean landscape) {
        try (PDDocument document = new PDDocument();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDRectangle rect = landscape
                    ? new PDRectangle(PDRectangle.A4.getHeight(), PDRectangle.A4.getWidth())
                    : PDRectangle.A4;
            PDType1Font regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDType1Font bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

            PDPage page = new PDPage(rect);
            document.addPage(page);
            PDPageContentStream stream = new PDPageContentStream(document, page);

            float y = rect.getHeight() - MARGIN;
            stream.beginText();
            stream.setFont(bold, 13);
            stream.newLineAtOffset(MARGIN, y);
            stream.showText(sanitizePdfText(title));
            stream.endText();
            y -= 22f;

            int maxChars = landscape ? 125 : 92;
            stream.setFont(regular, 9);
            for (String rawLine : lines) {
                for (String wrappedLine : wrapLine(sanitizePdfText(rawLine), maxChars)) {
                    if (y < MARGIN + 16f) {
                        stream.close();
                        page = new PDPage(rect);
                        document.addPage(page);
                        stream = new PDPageContentStream(document, page);
                        stream.setFont(regular, 9);
                        y = rect.getHeight() - MARGIN;
                    }
                    stream.beginText();
                    stream.newLineAtOffset(MARGIN, y);
                    stream.showText(wrappedLine);
                    stream.endText();
                    y -= 13f;
                }
            }
            stream.close();

            document.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not generate PDF report", ex);
        }
    }

    private static CellStyle boldStyle(XSSFWorkbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        return style;
    }

    private static int addKeyVal(Sheet sheet, int rowIdx, CellStyle bold, String key, String val) {
        Row row = sheet.createRow(rowIdx);
        Cell kc = row.createCell(0);
        kc.setCellValue(key);
        kc.setCellStyle(bold);
        row.createCell(1).setCellValue(val == null ? "" : val);
        return rowIdx + 1;
    }

    private static List<String> wrapLine(String text, int maxChars) {
        if (text.isEmpty() || text.length() <= maxChars) {
            return List.of(text);
        }
        List<String> wrapped = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(text.length(), start + maxChars);
            if (end < text.length()) {
                int lastSpace = text.lastIndexOf(' ', end);
                if (lastSpace > start + 10) {
                    end = lastSpace;
                }
            }
            wrapped.add(text.substring(start, end).trim());
            start = end;
            while (start < text.length() && text.charAt(start) == ' ') {
                start++;
            }
        }
        return wrapped;
    }

    private static String sanitizePdfText(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder clean = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\u2014' || ch == '\u2013') {
                clean.append('-');
            } else if (ch == '\u00b7') {
                clean.append('|');
            } else if (ch >= 32 && ch <= 126) {
                clean.append(ch);
            } else if (ch >= 160 && ch <= 255) {
                clean.append(ch);
            } else {
                clean.append(' ');
            }
        }
        return clean.toString();
    }

    private static String safeSheetName(String raw) {
        String cleaned = raw.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        return cleaned.length() > 31 ? cleaned.substring(0, 31) : cleaned;
    }
}
