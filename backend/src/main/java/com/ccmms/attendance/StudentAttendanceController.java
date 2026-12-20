package com.ccmms.attendance;

import com.ccmms.attendance.AttendanceDtos.StudentAttendanceResponse;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student")
public class StudentAttendanceController {

    private final AttendanceService attendanceService;

    public StudentAttendanceController(AttendanceService attendanceService) {
        this.attendanceService = attendanceService;
    }

    @GetMapping("/me/attendance")
    public StudentAttendanceResponse myAttendance(
            @RequestParam(required = false) UUID classSectionId,
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return attendanceService.getStudentSelfAttendance(classSectionId, year, month);
    }
}
