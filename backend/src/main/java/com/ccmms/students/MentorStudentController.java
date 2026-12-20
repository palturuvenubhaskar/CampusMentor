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
@RequestMapping("/api/mentor/students")
public class MentorStudentController {

    private final StudentService studentService;

    public MentorStudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<StudentSummaryDto> list(@RequestParam(required = false) String q) {
        return studentService.listMentorStudents(q);
    }

    @GetMapping("/{studentId}")
    public StudentProfileDto get(@PathVariable UUID studentId) {
        return studentService.getMentorStudent(studentId);
    }
}
