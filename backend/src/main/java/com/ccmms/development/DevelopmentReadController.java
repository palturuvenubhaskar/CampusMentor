package com.ccmms.development;

import com.ccmms.development.DevelopmentDtos.DevelopmentRecordDto;
import com.ccmms.files.PrivateFileService.StoredFileContent;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class DevelopmentReadController {

    private final DevelopmentService developmentService;

    public DevelopmentReadController(DevelopmentService developmentService) {
        this.developmentService = developmentService;
    }

    @GetMapping("/hod/students/{studentId}/development")
    public List<DevelopmentRecordDto> hodList(@PathVariable UUID studentId) {
        return developmentService.listHodStudentRecords(studentId);
    }

    @GetMapping("/hod/development/{recordId}/evidence")
    public ResponseEntity<byte[]> hodEvidence(@PathVariable UUID recordId) {
        return asAttachment(developmentService.downloadHodEvidence(recordId));
    }

    @GetMapping("/admin/students/{studentId}/development")
    public List<DevelopmentRecordDto> adminList(@PathVariable UUID studentId) {
        return developmentService.listAdminStudentRecords(studentId);
    }

    @GetMapping("/admin/development/{recordId}/evidence")
    public ResponseEntity<byte[]> adminEvidence(@PathVariable UUID recordId) {
        return asAttachment(developmentService.downloadAdminEvidence(recordId));
    }

    @GetMapping("/student/me/development")
    public List<DevelopmentRecordDto> studentList() {
        return developmentService.listStudentSelfRecords();
    }

    @GetMapping("/student/me/development/{recordId}/evidence")
    public ResponseEntity<byte[]> studentEvidence(@PathVariable UUID recordId) {
        return asAttachment(developmentService.downloadStudentEvidence(recordId));
    }

    private static ResponseEntity<byte[]> asAttachment(StoredFileContent file) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.bytes());
    }
}
