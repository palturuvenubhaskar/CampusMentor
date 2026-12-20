package com.ccmms.academics;

import com.ccmms.academics.AcademicsDtos.ExamActionRequest;
import com.ccmms.academics.AcademicsDtos.ExamDto;
import com.ccmms.academics.AcademicsDtos.ExamMarksSheetResponse;
import com.ccmms.academics.AcademicsDtos.HodAcademicsOverviewResponse;
import com.ccmms.academics.AcademicsDtos.MarkAuditDto;
import com.ccmms.academics.AcademicsDtos.RequiredRemarksRequest;
import com.ccmms.academics.AcademicsDtos.StudentAcademicsResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod")
public class HodAcademicsController {

    private final AcademicsService academicsService;

    public HodAcademicsController(AcademicsService academicsService) {
        this.academicsService = academicsService;
    }

    @GetMapping("/academics")
    public HodAcademicsOverviewResponse overview() {
        return academicsService.getHodAcademicsOverview();
    }

    @GetMapping("/academics/exams/{examId}/marks")
    public ExamMarksSheetResponse getExamMarks(@PathVariable UUID examId) {
        return academicsService.getHodExamMarks(examId);
    }

    @GetMapping("/academics/exams/{examId}/audit")
    public List<MarkAuditDto> examAudit(@PathVariable UUID examId) {
        return academicsService.getHodExamAudit(examId);
    }

    @PostMapping("/academics/exams/{examId}/verify")
    public ExamDto verifyExam(
            @PathVariable UUID examId,
            @Valid @RequestBody(required = false) ExamActionRequest request) {
        return academicsService.verifyHodExam(examId, request == null ? null : request.remarks());
    }

    @PostMapping("/academics/exams/{examId}/return")
    public ExamDto returnExam(
            @PathVariable UUID examId, @Valid @RequestBody RequiredRemarksRequest request) {
        return academicsService.returnHodExam(examId, request.remarks());
    }

    @GetMapping("/students/{studentId}/academics")
    public StudentAcademicsResponse studentAcademics(@PathVariable UUID studentId) {
        return academicsService.getHodStudentAcademics(studentId);
    }
}
