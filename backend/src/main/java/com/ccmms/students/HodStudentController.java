package com.ccmms.students;

import com.ccmms.students.StudentDtos.StudentProfileDto;
import com.ccmms.students.StudentDtos.StudentSummaryDto;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod/students")
public class HodStudentController {

    private final StudentService studentService;

    public HodStudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<StudentSummaryDto> list(
            @RequestParam(required = false) UUID classSectionId,
            @RequestParam(required = false) String q) {
        return studentService.listHodStudents(classSectionId, q);
    }

    @GetMapping("/{studentId}")
    public StudentProfileDto get(@PathVariable UUID studentId) {
        return studentService.getHodStudent(studentId);
    }
}
