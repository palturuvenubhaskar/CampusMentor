package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceDtos.AttendanceAuditDto;
import com.ccmms.attendance.AttendanceDtos.BulkAttendanceRequest;
import com.ccmms.attendance.AttendanceDtos.MentorDashboardResponse;
import com.ccmms.attendance.AttendanceDtos.MonthlyRegisterResponse;
import com.ccmms.attendance.AttendanceDtos.SaveAttendanceRequest;
import com.ccmms.attendance.AttendanceDtos.StudentAttendanceResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mentor")
public class MentorAttendanceController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AttendanceService attendanceService;
    private final AttendanceExportService exportService;

    public MentorAttendanceController(
            AttendanceService attendanceService,
            AttendanceExportService exportService) {
        this.attendanceService = attendanceService;
        this.exportService = exportService;
    }

    @GetMapping("/dashboard")
    public MentorDashboardResponse dashboard() {
        return attendanceService.getMentorDashboard();
    }

    @GetMapping("/attendance/register")
    public MonthlyRegisterResponse register(
            @RequestParam int year,
            @RequestParam int month) {
        return attendanceService.getMentorMonthlyRegister(year, month);
    }

    @PutMapping("/attendance/entries")
    public MonthlyRegisterResponse saveEntries(@Valid @RequestBody SaveAttendanceRequest request) {
        return attendanceService.saveMentorEntries(request);
    }

    @PutMapping("/attendance/bulk")
    public MonthlyRegisterResponse bulkDay(@Valid @RequestBody BulkAttendanceRequest request) {
        return attendanceService.bulkMentorDay(request);
    }

    @GetMapping("/attendance/audit")
    public List<AttendanceAuditDto> audit(
            @RequestParam int year,
            @RequestParam int month) {
        return attendanceService.getMentorMonthlyAudit(year, month);
    }

    @GetMapping("/attendance/export")
    public ResponseEntity<byte[]> export(
            @RequestParam int year,
            @RequestParam int month) {
        MonthlyRegisterResponse register = attendanceService.getMentorMonthlyRegister(year, month);
        byte[] bytes = exportService.exportMonthlyRegister(register);
        String filename = String.format("attendance-%d-%02d.xlsx", register.year(), register.month());
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .body(bytes);
    }

    @GetMapping("/students/{studentId}/attendance")
    public StudentAttendanceResponse studentAttendance(
            @PathVariable UUID studentId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return attendanceService.getMentorStudentAttendance(studentId, year, month);
    }
}
