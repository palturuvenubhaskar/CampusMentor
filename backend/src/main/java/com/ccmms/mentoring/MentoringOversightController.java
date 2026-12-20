package com.ccmms.mentoring;

import com.ccmms.mentoring.MentoringDtos.MentoringSessionDto;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class MentoringOversightController {

    private final MentoringService mentoringService;

    public MentoringOversightController(MentoringService mentoringService) {
        this.mentoringService = mentoringService;
    }

    @GetMapping("/hod/mentoring")
    public List<MentoringSessionDto> hodDepartmentMentoring(
            @RequestParam(required = false) UUID classSectionId) {
        return mentoringService.listHodDepartmentSessions(classSectionId);
    }

    @GetMapping("/hod/students/{studentId}/mentoring")
    public List<MentoringSessionDto> hodStudentMentoring(@PathVariable UUID studentId) {
        return mentoringService.listHodStudentSessions(studentId);
    }

    @GetMapping("/admin/students/{studentId}/mentoring")
    public List<MentoringSessionDto> adminStudentMentoring(@PathVariable UUID studentId) {
        return mentoringService.listAdminStudentSessions(studentId);
    }
}
