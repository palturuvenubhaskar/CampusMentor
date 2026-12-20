package com.ccmms.students;

import com.ccmms.students.StudentDtos.StudentSelfProfileDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student")
public class StudentSelfProfileController {

    private final StudentService studentService;

    public StudentSelfProfileController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping("/me/profile")
    public StudentSelfProfileDto myProfile() {
        return studentService.getStudentSelfProfile();
    }
}
