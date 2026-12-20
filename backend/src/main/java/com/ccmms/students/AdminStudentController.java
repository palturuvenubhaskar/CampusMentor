package com.ccmms.students;

import com.ccmms.identity.IdentityDtos.TemporaryPasswordResponse;
import com.ccmms.students.StudentDtos.CreateStudentRequest;
import com.ccmms.students.StudentDtos.CreatedStudentResponse;
import com.ccmms.students.StudentDtos.StudentProfileDto;
import com.ccmms.students.StudentDtos.StudentSummaryDto;
import com.ccmms.students.StudentDtos.TransitionEnrollmentRequest;
import com.ccmms.students.StudentDtos.UpdateStudentRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/students")
public class AdminStudentController {

    private final StudentService studentService;

    public AdminStudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    public List<StudentSummaryDto> list(
            @RequestParam(required = false) UUID classSectionId,
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String q) {
        return studentService.listAdminStudents(classSectionId, departmentId, active, q);
    }

    @GetMapping("/{id}")
    public StudentProfileDto get(@PathVariable UUID id) {
        return studentService.getAdminStudent(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreatedStudentResponse create(@Valid @RequestBody CreateStudentRequest request) {
        return studentService.createStudent(request);
    }

    @PatchMapping("/{id}")
    public StudentProfileDto update(
            @PathVariable UUID id, @Valid @RequestBody UpdateStudentRequest request) {
        return studentService.updateStudent(id, request);
    }

    @PostMapping("/{id}/enrollments")
    public StudentProfileDto transitionEnrollment(
            @PathVariable UUID id, @Valid @RequestBody TransitionEnrollmentRequest request) {
        return studentService.transitionEnrollment(id, request);
    }

    @PostMapping("/{id}/activate")
    public StudentProfileDto activate(@PathVariable UUID id) {
        return studentService.setStudentActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public StudentProfileDto deactivate(@PathVariable UUID id) {
        return studentService.setStudentActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        studentService.deleteStudent(id);
    }

    @PostMapping("/{id}/reset-password")
    public TemporaryPasswordResponse resetPassword(@PathVariable UUID id) {
        return studentService.resetStudentPassword(id);
    }
}
