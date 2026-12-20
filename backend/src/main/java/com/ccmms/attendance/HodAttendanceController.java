package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceDtos.AttendanceAuditDto;
import com.ccmms.attendance.AttendanceDtos.MonthlyRegisterResponse;
import com.ccmms.attendance.AttendanceDtos.StudentAttendanceResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod")
public class HodAttendanceController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AttendanceService attendanceService;
    private final AttendanceExportService exportService;

    public HodAttendanceController(
            AttendanceService attendanceService,
            AttendanceExportService exportService) {
        this.attendanceService = attendanceService;
        this.exportService = exportService;
    }

    @GetMapping("/classes/{classSectionId}/attendance")
    public MonthlyRegisterResponse classRegister(
            @PathVariable UUID classSectionId,
            @RequestParam int year,
            @RequestParam int month) {
        return attendanceService.getHodClassRegister(classSectionId, year, month);
    }

    @GetMapping("/classes/{classSectionId}/attendance/audit")
    public List<AttendanceAuditDto> classAudit(
            @PathVariable UUID classSectionId,
            @RequestParam int year,
            @RequestParam int month) {
        return attendanceService.getHodClassMonthlyAudit(classSectionId, year, month);
    }

    @GetMapping("/classes/{classSectionId}/attendance/export")
    public ResponseEntity<byte[]> exportClassRegister(
            @PathVariable UUID classSectionId,
            @RequestParam int year,
            @RequestParam int month) {
        MonthlyRegisterResponse register = attendanceService.getHodClassRegister(classSectionId, year, month);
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
        return attendanceService.getHodStudentAttendance(studentId, year, month);
    }
}
