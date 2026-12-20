package com.ccmms.reporting;

import com.ccmms.reporting.ReportingDtos.StudentSummaryReportDto;
import com.ccmms.reporting.ReportingDtos.TabularReportDto;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class ReportingControllers {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportingService reportingService;
    private final ReportExportRenderer exportRenderer;

    public ReportingControllers(
            ReportingService reportingService, ReportExportRenderer exportRenderer) {
        this.reportingService = reportingService;
        this.exportRenderer = exportRenderer;
    }

    // --- Admin (Institution scope) ---

    @GetMapping("/admin/reports/{type}")
    public TabularReportDto adminReport(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID classSectionId) {
        return reportingService.getAdminCohortReport(type, departmentId, classSectionId);
    }

    @GetMapping("/admin/reports/{type}/excel")
    public ResponseEntity<byte[]> adminReportExcel(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID classSectionId) {
        TabularReportDto report = reportingService.getAdminCohortReport(type, departmentId, classSectionId);
        return xlsxResponse(exportRenderer.toExcel(report), slug(type) + "-report.xlsx");
    }

    @GetMapping("/admin/reports/{type}/pdf")
    public ResponseEntity<byte[]> adminReportPdf(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) UUID classSectionId) {
        TabularReportDto report = reportingService.getAdminCohortReport(type, departmentId, classSectionId);
        return pdfResponse(exportRenderer.toPdf(report), slug(type) + "-report.pdf");
    }

    @GetMapping("/admin/reports/students/{studentId}/summary")
    public StudentSummaryReportDto adminStudentSummary(@PathVariable UUID studentId) {
        return reportingService.getAdminStudentSummary(studentId);
    }

    @GetMapping("/admin/reports/students/{studentId}/summary/excel")
    public ResponseEntity<byte[]> adminStudentSummaryExcel(@PathVariable UUID studentId) {
        return xlsxResponse(
                exportRenderer.studentSummaryToExcel(reportingService.getAdminStudentSummary(studentId)),
                "student-summary.xlsx");
    }

    @GetMapping("/admin/reports/students/{studentId}/summary/pdf")
    public ResponseEntity<byte[]> adminStudentSummaryPdf(@PathVariable UUID studentId) {
        return pdfResponse(
                exportRenderer.studentSummaryToPdf(reportingService.getAdminStudentSummary(studentId)),
                "student-summary.pdf");
    }

    // --- HOD (Assigned department scope) ---

    @GetMapping("/hod/reports/{type}")
    public TabularReportDto hodReport(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID classSectionId) {
        return reportingService.getHodCohortReport(type, classSectionId);
    }

    @GetMapping("/hod/reports/{type}/excel")
    public ResponseEntity<byte[]> hodReportExcel(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID classSectionId) {
        TabularReportDto report = reportingService.getHodCohortReport(type, classSectionId);
        return xlsxResponse(exportRenderer.toExcel(report), "dept-" + slug(type) + "-report.xlsx");
    }

    @GetMapping("/hod/reports/{type}/pdf")
    public ResponseEntity<byte[]> hodReportPdf(
            @PathVariable ReportType type,
            @RequestParam(required = false) UUID classSectionId) {
        TabularReportDto report = reportingService.getHodCohortReport(type, classSectionId);
        return pdfResponse(exportRenderer.toPdf(report), "dept-" + slug(type) + "-report.pdf");
    }

    @GetMapping("/hod/reports/students/{studentId}/summary")
    public StudentSummaryReportDto hodStudentSummary(@PathVariable UUID studentId) {
        return reportingService.getHodStudentSummary(studentId);
    }

    @GetMapping("/hod/reports/students/{studentId}/summary/excel")
    public ResponseEntity<byte[]> hodStudentSummaryExcel(@PathVariable UUID studentId) {
        return xlsxResponse(
                exportRenderer.studentSummaryToExcel(reportingService.getHodStudentSummary(studentId)),
                "student-summary.xlsx");
    }

    @GetMapping("/hod/reports/students/{studentId}/summary/pdf")
    public ResponseEntity<byte[]> hodStudentSummaryPdf(@PathVariable UUID studentId) {
        return pdfResponse(
                exportRenderer.studentSummaryToPdf(reportingService.getHodStudentSummary(studentId)),
                "student-summary.pdf");
    }

    // --- Class Mentor (Assigned class scope, D-02) ---

    @GetMapping("/mentor/reports/{type}")
    public TabularReportDto mentorReport(@PathVariable ReportType type) {
        return reportingService.getMentorCohortReport(type);
    }

    @GetMapping("/mentor/reports/{type}/excel")
    public ResponseEntity<byte[]> mentorReportExcel(@PathVariable ReportType type) {
        TabularReportDto report = reportingService.getMentorCohortReport(type);
        return xlsxResponse(exportRenderer.toExcel(report), "class-" + slug(type) + "-report.xlsx");
    }

    @GetMapping("/mentor/reports/{type}/pdf")
    public ResponseEntity<byte[]> mentorReportPdf(@PathVariable ReportType type) {
        TabularReportDto report = reportingService.getMentorCohortReport(type);
        return pdfResponse(exportRenderer.toPdf(report), "class-" + slug(type) + "-report.pdf");
    }

    @GetMapping("/mentor/reports/students/{studentId}/summary")
    public StudentSummaryReportDto mentorStudentSummary(@PathVariable UUID studentId) {
        return reportingService.getMentorStudentSummary(studentId);
    }

    @GetMapping("/mentor/reports/students/{studentId}/summary/excel")
    public ResponseEntity<byte[]> mentorStudentSummaryExcel(@PathVariable UUID studentId) {
        return xlsxResponse(
                exportRenderer.studentSummaryToExcel(reportingService.getMentorStudentSummary(studentId)),
                "student-summary.xlsx");
    }

    @GetMapping("/mentor/reports/students/{studentId}/summary/pdf")
    public ResponseEntity<byte[]> mentorStudentSummaryPdf(@PathVariable UUID studentId) {
        return pdfResponse(
                exportRenderer.studentSummaryToPdf(reportingService.getMentorStudentSummary(studentId)),
                "student-summary.pdf");
    }

    // --- Student self-service ---

    @GetMapping("/student/me/reports/summary")
    public StudentSummaryReportDto studentSelfSummary() {
        return reportingService.getStudentSelfSummary();
    }

    @GetMapping("/student/me/reports/summary/excel")
    public ResponseEntity<byte[]> studentSelfSummaryExcel() {
        return xlsxResponse(
                exportRenderer.studentSummaryToExcel(reportingService.getStudentSelfSummary()),
                "my-academic-summary.xlsx");
    }

    @GetMapping("/student/me/reports/summary/pdf")
    public ResponseEntity<byte[]> studentSelfSummaryPdf() {
        return pdfResponse(
                exportRenderer.studentSummaryToPdf(reportingService.getStudentSelfSummary()),
                "my-academic-summary.pdf");
    }

    private static ResponseEntity<byte[]> xlsxResponse(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(bytes);
    }

    private static ResponseEntity<byte[]> pdfResponse(byte[] bytes, String filename) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(bytes);
    }

    private static String slug(ReportType type) {
        return type.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
