package com.ccmms.development;

import com.ccmms.development.DevelopmentDtos.DevelopmentRecordDto;
import com.ccmms.files.PrivateFileService.StoredFileContent;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/mentor")
public class MentorDevelopmentController {

    private final DevelopmentService developmentService;

    public MentorDevelopmentController(DevelopmentService developmentService) {
        this.developmentService = developmentService;
    }

    @GetMapping("/students/{studentId}/development")
    public List<DevelopmentRecordDto> listForStudent(@PathVariable UUID studentId) {
        return developmentService.listMentorStudentRecords(studentId);
    }

    @PostMapping(value = "/students/{studentId}/development", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DevelopmentRecordDto create(
            @PathVariable UUID studentId,
            @RequestParam DevelopmentCategory category,
            @RequestParam String title,
            @RequestParam(required = false) String organization,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String credentialId,
            @RequestParam(required = false) String skills,
            @RequestParam(required = false) String description,
            @RequestParam(defaultValue = "true") boolean published,
            @RequestParam(required = false) MultipartFile evidence) {
        return developmentService.createRecord(
                studentId, category, title, organization, outcome,
                startDate, endDate, credentialId, skills, description, published, evidence);
    }

    @PutMapping(value = "/development/{recordId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DevelopmentRecordDto update(
            @PathVariable UUID recordId,
            @RequestParam DevelopmentCategory category,
            @RequestParam String title,
            @RequestParam(required = false) String organization,
            @RequestParam(required = false) String outcome,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String credentialId,
            @RequestParam(required = false) String skills,
            @RequestParam(required = false) String description,
            @RequestParam(defaultValue = "true") boolean published,
            @RequestParam(required = false) MultipartFile evidence) {
        return developmentService.updateRecord(
                recordId, category, title, organization, outcome,
                startDate, endDate, credentialId, skills, description, published, evidence);
    }

    @DeleteMapping("/development/{recordId}")
    @ResponseStatus(org.springframework.http.HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID recordId) {
        developmentService.deleteRecord(recordId);
    }

    @GetMapping("/development/{recordId}/evidence")
    public ResponseEntity<byte[]> downloadEvidence(@PathVariable UUID recordId) {
        StoredFileContent file = developmentService.downloadMentorEvidence(recordId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.bytes());
    }
}
