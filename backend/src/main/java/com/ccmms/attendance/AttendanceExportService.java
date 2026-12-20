package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceDtos.MonthlyRegisterResponse;
import com.ccmms.attendance.AttendanceDtos.MonthlyRegisterRowDto;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;

/**
 * Generates Excel exports for monthly attendance registers without including
 * sensitive personal/guardian student fields (SECURITY_AND_PRIVACY.md section 2).
 */
@Component
public class AttendanceExportService {

    public byte[] exportMonthlyRegister(MonthlyRegisterResponse register) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            String monthName = Month.of(register.month()).getDisplayName(TextStyle.FULL, Locale.ENGLISH);
            Sheet sheet = workbook.createSheet(monthName + " " + register.year());

            CellStyle boldStyle = workbook.createCellStyle();
            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            boldStyle.setFont(boldFont);

            Row meta1 = sheet.createRow(0);
            meta1.createCell(0).setCellValue("Class:");
            meta1.getCell(0).setCellStyle(boldStyle);
            meta1.createCell(1).setCellValue(register.classSection().name());

            Row meta2 = sheet.createRow(1);
            meta2.createCell(0).setCellValue("Period:");
            meta2.getCell(0).setCellStyle(boldStyle);
            meta2.createCell(1).setCellValue(
                    monthName + " " + register.year()
                            + " | " + (register.classSection().academicYearName() == null
                            ? "" : register.classSection().academicYearName())
                            + " Semester " + register.classSection().semesterNumber()
                            + " | Threshold " + register.thresholdPercent() + "%");

            Row meta3 = sheet.createRow(2);
            meta3.createCell(0).setCellValue("Policy:");
            meta3.getCell(0).setCellStyle(boldStyle);
            meta3.createCell(1).setCellValue(
                    "Official % = P / (P + A). L (Approved Leave), H (Holiday), and - (Not Marked) are excluded.");

            int headerRowIdx = 4;
            Row header = sheet.createRow(headerRowIdx);
            int col = 0;
            String[] prefix = {"Roll No", "Admission No", "Student Name"};
            for (String title : prefix) {
                Cell cell = header.createCell(col++);
                cell.setCellValue(title);
                cell.setCellStyle(boldStyle);
            }
            for (int d = 1; d <= register.daysInMonth(); d++) {
                Cell cell = header.createCell(col++);
                cell.setCellValue(d);
                cell.setCellStyle(boldStyle);
            }
            String[] suffix = {"Present (P)", "Absent (A)", "Leave (L)", "Holiday (H)", "Not Marked", "Official %", "Threshold Status"};
            for (String title : suffix) {
                Cell cell = header.createCell(col++);
                cell.setCellValue(title);
                cell.setCellStyle(boldStyle);
            }

            int rowIdx = headerRowIdx + 1;
            for (MonthlyRegisterRowDto student : register.students()) {
                Row row = sheet.createRow(rowIdx++);
                int c = 0;
                row.createCell(c++).setCellValue(student.rollNumber());
                row.createCell(c++).setCellValue(student.admissionNumber());
                row.createCell(c++).setCellValue(student.fullName());
                for (int d = 1; d <= register.daysInMonth(); d++) {
                    AttendanceStatus status = student.statuses().get(d);
                    row.createCell(c++).setCellValue(status == null ? "-" : status.name());
                }
                row.createCell(c++).setCellValue(student.stats().presentCount());
                row.createCell(c++).setCellValue(student.stats().absentCount());
                row.createCell(c++).setCellValue(student.stats().approvedLeaveCount());
                row.createCell(c++).setCellValue(student.stats().holidayCount());
                row.createCell(c++).setCellValue(student.stats().notMarkedCount());
                if (student.stats().officialPercentage() == null) {
                    row.createCell(c++).setCellValue("-");
                    row.createCell(c++).setCellValue("Not marked");
                } else {
                    row.createCell(c++).setCellValue(student.stats().officialPercentage().doubleValue());
                    row.createCell(c++).setCellValue(
                            student.stats().belowThreshold() ? "Below threshold" : "Meets threshold");
                }
            }

            sheet.setColumnWidth(0, 12 * 256);
            sheet.setColumnWidth(1, 18 * 256);
            sheet.setColumnWidth(2, 26 * 256);
            for (int d = 0; d < register.daysInMonth(); d++) {
                sheet.setColumnWidth(3 + d, 5 * 256);
            }
            for (int s = 0; s < suffix.length; s++) {
                sheet.setColumnWidth(3 + register.daysInMonth() + s, 15 * 256);
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not export attendance register", ex);
        }
    }
}
