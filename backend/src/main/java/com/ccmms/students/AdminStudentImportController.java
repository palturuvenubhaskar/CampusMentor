package com.ccmms.students;

import com.ccmms.students.StudentDtos.StudentImportCommitResultDto;
import com.ccmms.students.StudentDtos.StudentImportPreviewDto;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin/students/import")
public class AdminStudentImportController {

    private static final MediaType XLSX_MEDIA_TYPE = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final StudentImportService importService;

    public AdminStudentImportController(StudentImportService importService) {
        this.importService = importService;
    }

    @GetMapping("/template")
    public ResponseEntity<byte[]> downloadTemplate() {
        byte[] content = importService.generateTemplate();
        return ResponseEntity.ok()
                .contentType(XLSX_MEDIA_TYPE)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"student-import-template.xlsx\"")
                .body(content);
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StudentImportPreviewDto preview(
            @RequestParam UUID classSectionId,
            @RequestPart("file") MultipartFile file) {
        return importService.preview(classSectionId, file);
    }

    @PostMapping("/{previewId}/commit")
    public StudentImportCommitResultDto commit(@PathVariable UUID previewId) {
        return importService.commit(previewId);
    }
}
