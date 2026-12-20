package com.ccmms.academics;

import com.ccmms.academics.AcademicsDtos.GradingPolicyDto;
import com.ccmms.academics.AcademicsDtos.StudentAcademicsResponse;
import com.ccmms.academics.AcademicsDtos.UpdateGradingPolicyRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminGradingPolicyController {

    private final GradingPolicyService gradingPolicyService;
    private final AcademicsService academicsService;

    public AdminGradingPolicyController(
            GradingPolicyService gradingPolicyService, AcademicsService academicsService) {
        this.gradingPolicyService = gradingPolicyService;
        this.academicsService = academicsService;
    }

    @GetMapping("/grading-policy")
    public GradingPolicyDto getPolicy() {
        return gradingPolicyService.getPolicy();
    }

    @PutMapping("/grading-policy")
    public GradingPolicyDto updatePolicy(@Valid @RequestBody UpdateGradingPolicyRequest request) {
        return gradingPolicyService.updatePolicy(request);
    }

    @GetMapping("/students/{studentId}/academics")
    public StudentAcademicsResponse studentAcademics(@PathVariable UUID studentId) {
        return academicsService.getAdminStudentAcademics(studentId);
    }
}
