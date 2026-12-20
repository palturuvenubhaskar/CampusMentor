package com.ccmms.academics;

import com.ccmms.academics.AcademicsDtos.GradingPolicyDto;
import com.ccmms.academics.AcademicsDtos.StudentAcademicsResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/me/academics")
public class StudentAcademicsController {

    private final AcademicsService academicsService;
    private final GradingPolicyService gradingPolicyService;

    public StudentAcademicsController(
            AcademicsService academicsService, GradingPolicyService gradingPolicyService) {
        this.academicsService = academicsService;
        this.gradingPolicyService = gradingPolicyService;
    }

    @GetMapping
    public StudentAcademicsResponse myAcademics() {
        return academicsService.getStudentSelfAcademics();
    }

    @GetMapping("/grading-policy")
    public GradingPolicyDto gradingPolicy() {
        return gradingPolicyService.getPolicy();
    }
}
