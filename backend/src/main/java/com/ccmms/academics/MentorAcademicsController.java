package com.ccmms.academics;

import com.ccmms.academics.AcademicsDtos.CreateExamRequest;
import com.ccmms.academics.AcademicsDtos.CreateSubjectOfferingRequest;
import com.ccmms.academics.AcademicsDtos.ExamDto;
import com.ccmms.academics.AcademicsDtos.ExamMarksSheetResponse;
import com.ccmms.academics.AcademicsDtos.GradingPolicyDto;
import com.ccmms.academics.AcademicsDtos.MarkAuditDto;
import com.ccmms.academics.AcademicsDtos.MarksImportCommitResultDto;
import com.ccmms.academics.AcademicsDtos.MarksImportPreviewDto;
import com.ccmms.academics.AcademicsDtos.MentorAcademicsOverviewResponse;
import com.ccmms.academics.AcademicsDtos.RequiredRemarksRequest;
import com.ccmms.academics.AcademicsDtos.SaveExamMarksRequest;
import com.ccmms.academics.AcademicsDtos.StudentAcademicsResponse;
import com.ccmms.academics.AcademicsDtos.SubjectOfferingDto;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/mentor")
public class MentorAcademicsController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final AcademicsService academicsService;
    private final MarksImportService marksImportService;
    private final GradingPolicyService gradingPolicyService;

    public MentorAcademicsController(
            AcademicsService academicsService,
            MarksImportService marksImportService,
            GradingPolicyService gradingPolicyService) {
        this.academicsService = academicsService;
        this.marksImportService = marksImportService;
        this.gradingPolicyService = gradingPolicyService;
    }

    @GetMapping("/academics")
    public MentorAcademicsOverviewResponse overview() {
        return academicsService.getMentorOverview();
    }

    @GetMapping("/academics/grading-policy")
    public GradingPolicyDto gradingPolicy() {
        return gradingPolicyService.getPolicy();
    }

    @PostMapping("/academics/offerings")
    public SubjectOfferingDto createOffering(@Valid @RequestBody CreateSubjectOfferingRequest request) {
        return academicsService.createMentorOffering(request);
    }

    @PostMapping("/academics/offerings/{offeringId}/exams")
    public ExamDto createExam(
            @PathVariable UUID offeringId, @Valid @RequestBody CreateExamRequest request) {
        return academicsService.createMentorExam(offeringId, request);
    }

    @GetMapping("/academics/exams/{examId}/marks")
    public ExamMarksSheetResponse getExamMarks(@PathVariable UUID examId) {
        return academicsService.getMentorExamMarks(examId);
    }

    @PutMapping("/academics/exams/{examId}/marks")
    public ExamMarksSheetResponse saveExamMarks(
            @PathVariable UUID examId, @Valid @RequestBody SaveExamMarksRequest request) {
        return academicsService.saveMentorExamMarks(examId, request);
    }

    @GetMapping("/academics/exams/{examId}/audit")
    public List<MarkAuditDto> examAudit(@PathVariable UUID examId) {
        return academicsService.getMentorExamAudit(examId);
    }

    @PostMapping("/academics/exams/{examId}/submit")
    public ExamDto submitExam(@PathVariable UUID examId) {
        return academicsService.submitExamForVerification(examId);
    }

    @PostMapping("/academics/exams/{examId}/reopen")
    public ExamDto reopenExam(
            @PathVariable UUID examId, @Valid @RequestBody RequiredRemarksRequest request) {
        return academicsService.reopenExamToDraft(examId, request.remarks());
    }

    @GetMapping("/academics/exams/{examId}/import/template")
    public ResponseEntity<byte[]> downloadImportTemplate(@PathVariable UUID examId) {
        byte[] bytes = marksImportService.generateTemplate(examId);
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("marks-import-template.xlsx").build().toString())
                .body(bytes);
    }

    @PostMapping(value = "/academics/exams/{examId}/import/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public MarksImportPreviewDto previewImport(
            @PathVariable UUID examId, @RequestParam("file") MultipartFile file) {
        return marksImportService.preview(examId, file);
    }

    @PostMapping("/academics/imports/{previewId}/commit")
    public MarksImportCommitResultDto commitImport(@PathVariable UUID previewId) {
        return marksImportService.commit(previewId);
    }

    @GetMapping("/students/{studentId}/academics")
    public StudentAcademicsResponse studentAcademics(@PathVariable UUID studentId) {
        return academicsService.getMentorStudentAcademics(studentId);
    }
}
