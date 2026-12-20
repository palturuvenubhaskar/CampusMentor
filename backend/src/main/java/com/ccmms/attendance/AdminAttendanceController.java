package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceDtos.AttendancePolicyResponse;
import com.ccmms.attendance.AttendanceDtos.MonthlyRegisterResponse;
import com.ccmms.attendance.AttendanceDtos.StudentAttendanceResponse;
import com.ccmms.attendance.AttendanceDtos.UpdateInstitutionPolicyRequest;
import com.ccmms.attendance.AttendanceDtos.UpdateSemesterPolicyRequest;
import jakarta.validation.Valid;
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
@RequestMapping("/api/admin")
public class AdminAttendanceController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AttendancePolicyService policyService;
    private final AttendanceService attendanceService;
    private final AttendanceExportService exportService;

    public AdminAttendanceController(
            AttendancePolicyService policyService,
            AttendanceService attendanceService,
            AttendanceExportService exportService) {
        this.policyService = policyService;
        this.attendanceService = attendanceService;
        this.exportService = exportService;
    }

    @GetMapping("/attendance-policy")
    public AttendancePolicyResponse getPolicy() {
        return policyService.getPolicy();
    }

    @PutMapping("/attendance-policy/institution")
    public AttendancePolicyResponse updateInstitutionPolicy(
            @Valid @RequestBody UpdateInstitutionPolicyRequest request) {
        return policyService.updateInstitutionPolicy(request);
    }

    @PutMapping("/attendance-policy/semester")
    public AttendancePolicyResponse updateSemesterPolicy(
            @Valid @RequestBody UpdateSemesterPolicyRequest request) {
        return policyService.updateSemesterPolicy(request);
    }

    @GetMapping("/classes/{classSectionId}/attendance")
    public MonthlyRegisterResponse classRegister(
            @PathVariable UUID classSectionId,
            @RequestParam int year,
            @RequestParam int month) {
        return attendanceService.getAdminClassRegister(classSectionId, year, month);
    }

    @GetMapping("/classes/{classSectionId}/attendance/export")
    public ResponseEntity<byte[]> exportClassRegister(
            @PathVariable UUID classSectionId,
            @RequestParam int year,
            @RequestParam int month) {
        MonthlyRegisterResponse register = attendanceService.getAdminClassRegister(classSectionId, year, month);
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
            @RequestParam(required = false) UUID classSectionId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return attendanceService.getAdminStudentAttendance(studentId, classSectionId, year, month);
    }
}
